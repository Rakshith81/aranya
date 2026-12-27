package com.rakshith.mypersonalos.ui.readlisten.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import java.io.File

/**
 * The reading cache is deliberately separate from the finance/task databases.
 * Clearing or pruning news can never touch a personal record.
 */
@Database(
    entities = [ReadingSourceEntity::class, ReadingItemEntity::class],
    version = 1,
    exportSchema = true
)
abstract class ReadingDatabase : RoomDatabase() {
    abstract fun readingDao(): ReadingDao

    companion object {
        // Keep the original file name: sources, saved items and read state live
        // here, so renaming the database resets the whole Read & Listen library.
        private const val DATABASE_NAME = "grove-reading.db"

        // 2.10.0 briefly renamed the cache to aranya-reading.db. If a device
        // only has that file (fresh 2.10.0 install), adopt it on upgrade.
        private const val RENAMED_DATABASE_NAME = "aranya-reading.db"

        @Volatile private var instance: ReadingDatabase? = null

        fun get(context: Context): ReadingDatabase = instance ?: synchronized(this) {
            instance ?: run {
                migrateRenamedDatabase(context.applicationContext)
                Room.databaseBuilder(
                    context.applicationContext,
                    ReadingDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
        }

        private fun migrateRenamedDatabase(context: Context) {
            val target = context.getDatabasePath(DATABASE_NAME)
            if (target.exists()) return
            val source = context.getDatabasePath(RENAMED_DATABASE_NAME)
            if (!source.exists()) return
            source.parentFile?.mkdirs()
            for (suffix in listOf("", "-wal", "-shm", "-journal")) {
                val from = File(source.path + suffix)
                if (!from.exists()) continue
                runCatching { from.copyTo(File(target.path + suffix), overwrite = true) }
            }
        }
    }
}
