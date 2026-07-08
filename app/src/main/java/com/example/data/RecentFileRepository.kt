package com.example.data

import kotlinx.coroutines.flow.Flow

class RecentFileRepository(private val recentFileDao: RecentFileDao) {
    val recentFiles: Flow<List<RecentFile>> = recentFileDao.getRecentFiles()

    suspend fun insert(recentFile: RecentFile) {
        recentFileDao.insertRecentFile(recentFile)
    }

    suspend fun deleteByUri(uri: String) {
        recentFileDao.deleteRecentFileByUri(uri)
    }

    suspend fun clearAll() {
        recentFileDao.clearAllRecents()
    }
}
