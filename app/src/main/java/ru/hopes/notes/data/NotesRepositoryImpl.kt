package ru.hopes.notes.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.hopes.notes.domain.ContentItem
import ru.hopes.notes.domain.Note
import ru.hopes.notes.domain.NotesRepository
import javax.inject.Inject

class NotesRepositoryImpl @Inject constructor(
    private val notesDao: NotesDao,
    private val imageFileManager: ImageFileManager
) : NotesRepository {


    override suspend fun addNote(
        title: String,
        content: List<ContentItem>,
        isPinned: Boolean,
        updatedAt: Long
    ) {
        val processedContent = content.processForStorage()
        val noteDbModel = NoteDbModel(0, title, updatedAt, isPinned)
        val noteId = notesDao.addNote(noteDbModel).toInt()
        val contentItems = processedContent.toContentItemDbModels(noteId)
        notesDao.addNoteContent(contentItems)
    }

    override suspend fun deleteNote(noteId: Int) {
        val note = notesDao.getNote(noteId).toEntity()
        notesDao.deleteNote(noteId)

        note.content
            .filterIsInstance<ContentItem.Image>()
            .map { it.url }
            .forEach {
                imageFileManager.deleteImage(it)
            }
    }

    override suspend fun editNote(note: Note) {
        val oldNote = notesDao.getNote(note.id).toEntity()

        val oldUrls = oldNote.content.filterIsInstance<ContentItem.Image>().map { it.url }
        val newUrls = note.content.filterIsInstance<ContentItem.Image>().map { it.url }
        val removedUrls = oldUrls - newUrls

        removedUrls.forEach {
            imageFileManager.deleteImage(it)
        }

        val processesContent = note.content.processForStorage()
        val processedNote = note.copy(content = processesContent)

        notesDao.addNote(processedNote.toDbModel())
        notesDao.deleteNoteContent(note.id)
        notesDao.addNoteContent(processesContent.toContentItemDbModels(note.id))
    }

    override fun getAllNotes(): Flow<List<Note>> {
        return notesDao.getAllNote().map { it.toEntities() }
    }

    override suspend fun getNote(noteId: Int): Note {
        return notesDao.getNote(noteId).toEntity()
    }

    override fun searchNotes(query: String): Flow<List<Note>> {
        return notesDao.searchNotes(query).map { it.toEntities() }
    }

    override suspend fun switchPinnedStatus(noteId: Int) {
        notesDao.switchPinnedStatus(noteId)
    }

    private suspend fun List<ContentItem>.processForStorage(): List<ContentItem> {
        return map { contentItem ->
            when (contentItem) {
                is ContentItem.Image -> {
                    if (imageFileManager.isInternal(contentItem.url)) {
                        contentItem
                    } else {
                        val internalPath =
                            imageFileManager.copyImageToInternalStorage(contentItem.url)
                        ContentItem.Image(url = internalPath)
                    }
                }

                is ContentItem.Text -> contentItem
            }
        }
    }
}