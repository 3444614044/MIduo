package com.miduo.accountmanager.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.miduo.accountmanager.domain.model.Account

@Database(entities = [Account::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun accountDao(): AccountDao

    companion object {
        private const val DB_NAME = "miduo.db"
        private val lock = Any()

        /** v1 -> v2：新增 cookieLine 列（保留已有账号数据，不重建库） */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE accounts ADD COLUMN cookieLine TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        /**
         * 主进程与容器进程都会访问同一个库。
         * enableMultiInstanceInvalidation() 让容器进程写入后，主进程的 Flow 能收到失效通知并重新查询，
         * 从而实现「容器进程登录成功 -> 主进程列表刷新」。
         */
        fun get(context: Context): AppDatabase = instance ?: synchronized(lock) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DB_NAME
            )
                .enableMultiInstanceInvalidation()
                .addMigrations(MIGRATION_1_2)
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
