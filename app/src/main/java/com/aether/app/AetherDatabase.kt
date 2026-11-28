package com.aether.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Mission(val id: Long, val title: String, val detail: String, val done: Boolean)
data class VaultNote(val id: Long, val title: String, val body: String)

class AetherDatabase(context: Context) : SQLiteOpenHelper(context, "aether.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE missions(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, detail TEXT NOT NULL DEFAULT '', done INTEGER NOT NULL DEFAULT 0, created INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, body TEXT NOT NULL, created INTEGER NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun missions(): List<Mission> {
        val out = mutableListOf<Mission>()
        readableDatabase.rawQuery("SELECT id,title,detail,done FROM missions ORDER BY done ASC,created DESC", null).use { c ->
            while (c.moveToNext()) out += Mission(c.getLong(0), c.getString(1), c.getString(2), c.getInt(3) == 1)
        }
        return out
    }
    fun addMission(title: String, detail: String) {
        writableDatabase.insertOrThrow("missions", null, ContentValues().apply {
            put("title", title.trim()); put("detail", detail.trim()); put("created", System.currentTimeMillis())
        })
    }
    fun toggleMission(id: Long, done: Boolean) {
        writableDatabase.update("missions", ContentValues().apply { put("done", if (done) 1 else 0) }, "id=?", arrayOf(id.toString()))
    }
    fun deleteMission(id: Long) { writableDatabase.delete("missions", "id=?", arrayOf(id.toString())) }

    fun notes(): List<VaultNote> {
        val out = mutableListOf<VaultNote>()
        readableDatabase.rawQuery("SELECT id,title,body FROM notes ORDER BY created DESC", null).use { c ->
            while (c.moveToNext()) out += VaultNote(c.getLong(0), c.getString(1), c.getString(2))
        }
        return out
    }
    fun addNote(title: String, body: String) {
        writableDatabase.insertOrThrow("notes", null, ContentValues().apply {
            put("title", title.trim()); put("body", body.trim()); put("created", System.currentTimeMillis())
        })
    }
    fun deleteNote(id: Long) { writableDatabase.delete("notes", "id=?", arrayOf(id.toString())) }
}
