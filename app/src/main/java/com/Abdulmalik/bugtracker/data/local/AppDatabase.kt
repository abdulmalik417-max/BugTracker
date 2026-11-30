/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: AppDatabase.kt
 * Purpose: Configures the single offline-first Room database for issue records.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Room database holding the locally cached issues. */
@Database(
    entities = [IssueEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    /** Returns the data access object for issues. */
    abstract fun issueDao(): IssueDao

    companion object {
        private const val DATABASE_NAME = "bug_tracker_database"

        @Volatile
        private var instance: AppDatabase? = null

        /** Returns the process-wide database instance, creating it on first access. */
        fun get(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
        }
    }
}
