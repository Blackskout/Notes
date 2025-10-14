package ru.hopes.notes.presentation.screens.editing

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
                EditNoteState.Editing(note)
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
                        val newContent = ContentItem.Text(content = command.content)
                        val newNote = prevState.note.copy(content = listOf(newContent))
                        prevState.copy(note = newNote)
                    } else { //this else block is needed to transition to state Create, if we are going to have another State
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
                            editNoteUseCase(note)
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

    data class InputContent(val content: String) : EditNoteCommand

    data object Save : EditNoteCommand

    data object Back : EditNoteCommand

    data object Delete : EditNoteCommand
}

sealed interface EditNoteState {

    data object Initial : EditNoteState

    data class Editing(val note: Note) : EditNoteState {
        val isSaveEnabled: Boolean
            get() {
                return  when {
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