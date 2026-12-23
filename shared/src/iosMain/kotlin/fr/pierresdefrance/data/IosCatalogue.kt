package fr.pierresdefrance.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.Foundation.*

private val installation = Mutex()

/** Open once per app session. The caller owns the database and must close it. */
@OptIn(ExperimentalForeignApi::class)
@Throws(Exception::class)
suspend fun openIosCatalogue(): MonumentDatabase = installation.withLock {
    withContext(Dispatchers.Default) {
        val files = NSFileManager.defaultManager
        val cache = files.URLForDirectory(NSCachesDirectory, NSUserDomainMask, null, true, null)
        val directory = requireNotNull(cache?.path) + "/FlaneurCatalogue"
        check(files.createDirectoryAtPath(directory, true, null, null)) {
            "Impossible de créer le répertoire du catalogue."
        }
        val path = "$directory/$CATALOGUE_NAME"
        if (!files.fileExistsAtPath(path)) {
            val source = requireNotNull(NSBundle.mainBundle.pathForResource("monuments", "db")) {
                "monuments.db absent du bundle iOS."
            }
            // A cancelled or interrupted copy must never become the active database.
            val staging = "$path.partial"
            if (files.fileExistsAtPath(staging)) check(files.removeItemAtPath(staging, null))
            check(files.copyItemAtPath(source, staging, null)) { "Impossible de copier le catalogue." }
            check(files.moveItemAtPath(staging, path, null)) { "Impossible d’installer le catalogue." }
        }
        val db = Room.databaseBuilder<MonumentDatabase>(name = path)
            .setDriver(BundledSQLiteDriver()).build()
        try {
            // Room opens lazily. Validate both the schema and the external FTS index first.
            val repository = MonumentRepository(db)
            check(repository.total() > 0)
            repository.search("église")
            val obsolete = Regex("""monuments-[0-9a-f]{16}\.db(-wal|-shm|-journal|\.partial)?""")
            for (file in files.contentsOfDirectoryAtPath(directory, null).orEmpty().filterIsInstance<String>()) {
                if (!file.startsWith(CATALOGUE_NAME) && obsolete.matches(file)) {
                    files.removeItemAtPath("$directory/$file", null)
                }
            }
            db
        } catch (failure: Throwable) {
            db.close()
            throw failure
        }
    }
}
