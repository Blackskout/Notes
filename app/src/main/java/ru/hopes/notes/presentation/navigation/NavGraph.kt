package ru.hopes.notes.presentation.navigation

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ru.hopes.notes.presentation.screens.creation.CreateNoteScreen
import ru.hopes.notes.presentation.screens.editing.EditNoteScreen
import ru.hopes.notes.presentation.screens.notes.NotesScreen


@Preview
@Composable
fun NavGraph() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Screen.Notes.route
    ) {
        composable(Screen.Notes.route) {
            NotesScreen(
                onNoteClick = {
                    navController.navigate(Screen.EditNote.createRoute(it.id))
                },
                onAddNoteClick = {
                    navController.navigate(Screen.CreateNote.route)
                }
            )
        }
        composable(Screen.CreateNote.route) {
            CreateNoteScreen(onFinished = {
                navController.popBackStack()
            })
        }
        composable(Screen.EditNote.route) {
            val noteId = Screen.EditNote.getNoteId(it.arguments)
            EditNoteScreen(
                onFinished = {
                    navController.popBackStack()
                },
                noteId = noteId
            )
        }
    }
}


sealed class Screen(val route: String) {

    data object Notes : Screen("notes")

    data object CreateNote : Screen("create_note")


    data object EditNote : Screen("edit_note/{note_id}") {

        fun createRoute(noteId: Int): String {
            return "edit_note/$noteId"
        }

        fun getNoteId(arguments: Bundle?): Int {
            return arguments?.getString("note_id")?.toInt() ?: 0
        }
    }
}


//@Composable
//fun CustomNavGraph() {
//    val screen = remember {
//        mutableStateOf<CustomScreen>(CustomScreen.Notes)
//    }
//    val currentScreen = screen.value
//
//    when(currentScreen) {
//        CustomScreen.CreateNote -> {
//            CreateNoteScreen(onFinished = {
//                screen.value = CustomScreen.Notes
//            })
//        }
//        is CustomScreen.EditNote -> {
//            EditNoteScreen(
//                noteId = currentScreen.noteId,
//                onFinished = {
//                    screen.value = CustomScreen.Notes
//                }
//            )
//        }
//        CustomScreen.Notes -> {
//            NotesScreen(
//                onNoteClick = {
//                    screen.value = CustomScreen.EditNote(it.id)
//                },
//                onAddNoteClick = {
//                    screen.value = CustomScreen.CreateNote
//                }
//            )
//        }
//    }
//}

//sealed interface CustomScreen {
//
//    data object Notes : CustomScreen
//
//    data object CreateNote : CustomScreen
//
//    data class EditNote(val noteId: Int) : CustomScreen
//}