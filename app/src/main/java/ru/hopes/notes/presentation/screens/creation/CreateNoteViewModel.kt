package ru.hopes.notes.presentation.screens.creation

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.hopes.notes.domain.AddNoteUseCase
import ru.hopes.notes.domain.ContentItem
import ru.hopes.notes.domain.ContentItem.*
import javax.inject.Inject

@HiltViewModel()
class CreateNoteViewModel @Inject constructor(
    private val addNoteUseCase: AddNoteUseCase
) : ViewModel() {


    private val _state =
        MutableStateFlow<CreateNoteState>(CreateNoteState.Creation())  // You need to explicitly specify <CreateNoteState> so that Flow can type-check all command types correctly.
    val state = _state.asStateFlow()

    fun processCommand(command: CreateNoteCommand) {
        when (command) {
            CreateNoteCommand.Back -> {
                _state.update { CreateNoteState.Finished } // it's important to use .update instead of .value = because it helps avoid race condition
            }

            is CreateNoteCommand.InputContent -> {
                _state.update { prevState ->
                    if (prevState is CreateNoteState.Creation) {
                        val newContent = prevState.content
                            .mapIndexed { index, contentItem ->
                                if (index == command.index && contentItem is ContentItem.Text) {
                                    contentItem.copy(content = command.content)
                                } else {
                                    contentItem
                                }
                            }
                        prevState.copy(
                            content = newContent
                        )
                    } else {
                         prevState
                    }
                }
            }

            is CreateNoteCommand.InputTitle -> {
                _state.update { prevState ->
                    if (prevState is CreateNoteState.Creation) {
                        prevState.copy(
                            title = command.title
                        )
                    } else {
                        prevState
                    }

                }
            }

            CreateNoteCommand.Save -> {
                viewModelScope.launch {
                    _state.update { prevState ->
                        if (prevState is CreateNoteState.Creation) {
                            val title = prevState.title
                            val content = prevState.content.filter {
                                it !is ContentItem.Text || it.content.isNotBlank()
                            }
                            addNoteUseCase(title, content)
                            CreateNoteState.Finished
                        } else {
                            prevState
                        }
                    }
                }
            }

            is CreateNoteCommand.AddImage -> {

                _state.update { prevState ->
                    if (prevState is CreateNoteState.Creation) {
                        val newItems = prevState.content.toMutableList()
                        val lastItem = newItems.last()
                        if (lastItem is ContentItem.Text && lastItem.content.isBlank()) {
                            newItems.removeAt(newItems.lastIndex)
                        }
                        newItems.add(Image(command.uri.toString()))
                        newItems.add(Text(""))
                        prevState.copy(content = newItems)
                    } else {
                        prevState
                    }
                }
            }

            is CreateNoteCommand.DeleteImage -> {
                _state.update { prevState ->
                    if (prevState is CreateNoteState.Creation) {
                        prevState.content.toMutableList().apply {
                        removeAt(command.index)
                    }.let {
                            prevState.copy(content = it)
                        }
                } else {
                    prevState
                }
            }
        }
    }
}
}


sealed interface CreateNoteCommand {

    data class InputTitle(val title: String) : CreateNoteCommand

    data class InputContent(val content: String, val index: Int) : CreateNoteCommand

    data class AddImage(val uri: Uri) : CreateNoteCommand

    data class DeleteImage(val index: Int) : CreateNoteCommand

    data object Save : CreateNoteCommand

    data object Back : CreateNoteCommand
}

sealed interface CreateNoteState {

    data class Creation(
        val title: String = "",
        val content: List<ContentItem> = listOf(ContentItem.Text(""))
    ) : CreateNoteState {
        val isSaveEnabled: Boolean
            get() {
                return when {
                    title.isBlank() -> false
                    content.isEmpty() -> false
                    else -> {
                        content.any {
                            it !is ContentItem.Text || it.content.isNotBlank()
                        }
                    }
                }
            }
    }

    data object Finished : CreateNoteState
}