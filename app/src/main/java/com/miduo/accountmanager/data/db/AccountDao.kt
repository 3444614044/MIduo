package com.miduo.accountmanager.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.miduo.accountmanager.domain.model.Account
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC")
    fun observeAll(): Flow<List<Account>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC")
    suspend fun snapshot(): List<Account>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: String): Account?

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: Account)

    @Update
    suspend fun update(account: Account)

    @Delete
    suspend fun delete(account: Account)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: String)

    /** 清空登录态时一并清掉缓存的 Cookie 行，避免「清空后仍能一键上传旧 Cookie」 */
    @Query("UPDATE accounts SET loggedIn = 0, cookieReady = 0, cookieLine = '', displayName = NULL, avatarUrl = NULL")
    suspend fun resetAllLoginState()

    @Transaction
    suspend fun updateSortOrder(accounts: List<Account>) {
        accounts.forEachIndexed { index, account ->
            update(account.copy(sortOrder = index))
        }
    }
}
