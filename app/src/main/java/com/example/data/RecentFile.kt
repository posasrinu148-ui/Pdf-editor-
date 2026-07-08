package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_files")
data class RecentFile(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val uri: String,
    val name: String,
    val lastOpened: Long = System.currentTimeMillis(),
    val fileSize: String = "",
    val pageCount: Int = 0
)
