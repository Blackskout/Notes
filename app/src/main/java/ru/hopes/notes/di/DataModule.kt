package ru.hopes.notes.di

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import ru.hopes.notes.data.NotesDao
import ru.hopes.notes.data.NotesDataBase
import ru.hopes.notes.data.NotesRepositoryImpl
import ru.hopes.notes.domain.NotesRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {

    @Singleton
    @Binds
    fun bindNotesRepository(
        impl: NotesRepositoryImpl          // как будто бы должно быть наоборот
    ): NotesRepository

    companion object {

        @Singleton
        @Provides
        fun provideDatabase(
            @ApplicationContext context: Context,
        ): NotesDataBase {
            return Room.databaseBuilder(
                context = context,
                klass = NotesDataBase::class.java,
                name = "note.db"
            ).fallbackToDestructiveMigration(dropAllTables = true).build()
        }

        @Singleton
        @Provides
        fun provideNotesDao(
            database: NotesDataBase
        ): NotesDao {
            return database.notesDao()
        }
    }
}