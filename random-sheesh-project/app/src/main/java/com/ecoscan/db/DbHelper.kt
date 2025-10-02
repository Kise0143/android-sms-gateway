package com.ecoscan.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DbHelper(context: Context) : SQLiteOpenHelper(context, "ecoscan.db", null, 1) {

	override fun onCreate(db: SQLiteDatabase) {
		db.execSQL(
			"""
			CREATE TABLE categories(
				id INTEGER PRIMARY KEY AUTOINCREMENT,
				name TEXT NOT NULL UNIQUE,
				description TEXT NOT NULL
			)
			""".trimIndent()
		)

		// Prepopulate one entry per category
		db.execSQL(
			"""INSERT INTO categories(name, description) VALUES(
				'Recyclable',
				'Aluminum can: Clean, empty metal cans are widely recyclable. Rinse and place in the recycling bin; crushing is optional.'
			)"""
		)
		db.execSQL(
			"""INSERT INTO categories(name, description) VALUES(
				'Biodegradable',
				'Banana peel: Organic food waste breaks down naturally and is ideal for composting. Keep it out of recycling bins.'
			)"""
		)
		db.execSQL(
			"""INSERT INTO categories(name, description) VALUES(
				'Hazardous',
				'Radioactive waste drum (example of hazardous): Requires licensed handling and secure storage. Never place in household bins; contact local authorities.'
			)"""
		)
		db.execSQL(
			"""INSERT INTO categories(name, description) VALUES(
				'Unclassified / Mixed',
				'Mixed household trash: Contains multiple materials. Separate recyclables and compostables when possible; remaining items go to general waste.'
			)"""
		)
	}

	override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
		db.execSQL("DROP TABLE IF EXISTS categories")
		onCreate(db)
	}

	fun getDescriptionFor(name: String): String? {
		readableDatabase.rawQuery(
			"SELECT description FROM categories WHERE name = ?",
			arrayOf(name)
		).use { c ->
			return if (c.moveToFirst()) c.getString(0) else null
		}
	}
}

