package com.miduo.accountmanager.data.db

import androidx.room.TypeConverter
import com.miduo.accountmanager.domain.model.StartPage

class Converters {
    @TypeConverter
    fun fromStartPage(value: StartPage?): String = value?.name ?: StartPage.MI_ACCOUNT_CENTER.name

    @TypeConverter
    fun toStartPage(value: String?): StartPage = runCatching {
        StartPage.valueOf(value ?: StartPage.MI_ACCOUNT_CENTER.name)
    }.getOrDefault(StartPage.MI_ACCOUNT_CENTER)
}
