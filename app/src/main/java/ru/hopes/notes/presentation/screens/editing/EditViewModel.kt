package ru.hopes.notes.presentation.screens.editing

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.hopes.notes.domain.ContentItem
import ru.hopes.notes.domain.ContentItem.Image
import ru.hopes.notes.domain.ContentItem.Text
import ru.hopes.notes.domain.DeleteNoteUseCase
import ru.hopes.notes.domain.EditNoteUseCase
import ru.hopes.notes.domain.GetNoteUseCase
import ru.hopes.notes.domain.Note

@HiltViewModel(assistedFactory = EditViewModel.Factory::class)
class EditViewModel @AssistedInject constructor(
    private val editNoteUseCase: EditNoteUseCase,
    private val getNoteUseCase: GetNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase,
    @Assisted("noteId") private val noteId: Int,
) : ViewModel() {

    private val _state =
        MutableStateFlow<EditNoteState>(EditNoteState.Initial)  // You need to explicitly specify <CreateNoteState> so that Flow can type-check all command types correctly.
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.update {
                val note = getNoteUseCase(noteId)
                val content = if (note.content.lastOrNull() !is ContentItem.Text) {
                    note.content + ContentItem.Text("")
                } else {
                    note.content
                }
                EditNoteState.Editing(note.copy(content = content))
            }
        }
    }


    fun processCommand(command: EditNoteCommand) {
        when (command) {
            EditNoteCommand.Back -> {
                _state.update { EditNoteState.Finished } // it's important to use .update instead of .value = because it helps avoid race condition
                _state.value = EditNoteState.Finished
            }

            is EditNoteCommand.InputContent -> {
                _state.update { prevState ->
                    if (prevState is EditNoteState.Editing) {
                        val newContent = prevState.note
                            .content
                            .mapIndexed { index, contentItem ->
                                if (index == command.index && contentItem is ContentItem.Text) {
                                    contentItem.copy(content = command.content)
                                } else {
                                    contentItem
                                }
                            }
                        val newNote = prevState.note.copy(content = newContent)
                        prevState.copy(note = newNote)
                    } else {
                        prevState
                    }
                }
            }

            is EditNoteCommand.InputTitle -> {
                _state.update { prevState ->
                    if (prevState is EditNoteState.Editing) {
                        val newNote = prevState.note.copy(title = command.title)
                        prevState.copy(note = newNote)
                    } else {
                        prevState
                    }
                }
            }

            EditNoteCommand.Save -> {
                viewModelScope.launch {
                    _state.update { prevState ->
                        if (prevState is EditNoteState.Editing) {
                            val note = prevState.note
                            val content = note.content.filter {
                                it !is ContentItem.Text || it.content.isNotBlank()
                            }
                            editNoteUseCase(note.copy(content = content))
                            EditNoteState.Finished
                        } else {
                            prevState
                        }
                    }
                }
            }

            EditNoteCommand.Delete -> {
                viewModelScope.launch {
                    _state.update { prevState ->
                        if (prevState is EditNoteState.Editing) {
                            val note = prevState.note
                            deleteNoteUseCase(note.id)
                            EditNoteState.Finished
                        } else {
                            prevState
                        }
                    }
                }
            }

            is EditNoteCommand.AddImage -> {
                _state.update { prevState ->
                    if (prevState is EditNoteState.Editing) {
                        val oldNote = prevState.note
                        oldNote.content.toMutableList().apply {
                            val lastItem = last()
                            if (lastItem is Text && lastItem.content.isBlank()) {
                                removeAt(lastIndex)
                            }
                            add(Image(command.uri.toString()))
                            add(Text(""))
                        }.let {
                            val newNote = oldNote.copy(content = it)
                            prevState.copy(note = newNote)
                        }
                    } else {
                        prevState
                    }
                }
            }

            is EditNoteCommand.DeleteImage -> {
                _state.update { prevState ->
                    if (prevState is EditNoteState.Editing) {
                        val oldNote = prevState.note
                        oldNote.content.toMutableList().apply {
                            removeAt(command.index)
                        }.let {
                            val newNote = oldNote.copy(content = it)
                            prevState.copy(note = newNote)
                        }
                    } else {
                        prevState
                    }
                }
            }
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(
            @Assisted("noteId") noteId: Int
        ): EditViewModel
    }
}


sealed interface EditNoteCommand {

    data class InputTitle(val title: String) : EditNoteCommand

    data class InputContent(val content: String, val index: Int) : EditNoteCommand

    data class AddImage(val uri: Uri) : EditNoteCommand

    data class DeleteImage(val index: Int) : EditNoteCommand

    data object Delete : EditNoteCommand

    data object Save : EditNoteCommand

    data object Back : EditNoteCommand
}

sealed interface EditNoteState {

    data object Initial : EditNoteState

    data class Editing(val note: Note) : EditNoteState {
        val isSaveEnabled: Boolean
            get() {
                return when {
                    note.title.isBlank() -> false
                    note.content.isEmpty() -> false
                    else -> {
                        note.content.any {
                            it !is ContentItem.Text || it.content.isNotBlank()
                        }
                    }
                }
            }
    }

    data object Finished : EditNoteState
}