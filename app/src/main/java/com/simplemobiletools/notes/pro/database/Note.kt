package com.simplemobiletools.notes.pro.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val title: String,
    val value: String,

    @ColumnInfo(name = "is_private")
    val isPrivate: Boolean = false,

    @ColumnInfo(name = "creation_date")
    val creationDate: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "last_modified_date")
    val lastModifiedDate: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "pin_hash")
    val pinHash: String = "",

    @ColumnInfo(name = "pattern_hash")
    val patternHash: String = "",

    val imagePath: String = ""
)
