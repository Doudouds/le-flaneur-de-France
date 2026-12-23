package fr.pierresdefrance.data

import androidx.room.*
import android.content.Context
import android.util.Log
import androidx.sqlite.db.SupportSQLiteDatabase

fun MonumentDatabase.Companion.open(context: Context): MonumentDatabase {
    val app=context.applicationContext
    val name = CATALOGUE_NAME
    return Room.databaseBuilder(app,MonumentDatabase::class.java,name)
        .createFromAsset("monuments.db")
        .addCallback(object: RoomDatabase.Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                // Room has copied and validated the replacement. Only catalogue
                // files belong here; future personal databases must survive.
                for(old in app.databaseList().filter { it!=name &&
                    (it=="monuments.db" || Regex("monuments-[0-9a-f]{16}\\.db").matches(it)) }) {
                    runCatching { app.deleteDatabase(old) }
                        .onFailure { Log.w("MonumentDatabase","Could not remove obsolete catalogue",it) }
                }
            }
        }).build()
}
