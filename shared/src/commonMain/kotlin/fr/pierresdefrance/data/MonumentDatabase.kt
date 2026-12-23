package fr.pierresdefrance.data

import androidx.room.*

data class CataloguePoint(val id: Long, val latitude: Double, val longitude: Double)

@Dao
interface MonumentDao {
    // The prebuilt catalogue also contains FTS, list and map tables outside Room's schema.
    @RawQuery
    suspend fun rows(query: RoomRawQuery): List<MonumentRow>

    @RawQuery
    suspend fun mapItems(query: RoomRawQuery): List<MonumentMapItem>

    @RawQuery
    suspend fun coordinates(query: RoomRawQuery): List<CataloguePoint>

    @Query("SELECT count(*) FROM monuments")
    suspend fun total(): Int

    @Query("""SELECT m.id,m.name,m.commune,m.address,m.reference
        FROM monuments anchor JOIN monuments m
        ON m.latitude=anchor.latitude AND m.longitude=anchor.longitude
        WHERE anchor.id=:id ORDER BY m.searchName,m.id""")
    suspend fun mapChoices(id: Long): List<MapChoice>

    @Query("SELECT * FROM monuments WHERE id=:id")
    suspend fun detail(id: Long): MonumentDetail?

    @Query("SELECT * FROM monuments WHERE reference=:reference")
    suspend fun detailByReference(reference: String): MonumentDetail?
}

@ConstructedBy(MonumentDatabaseConstructor::class)
@Database(entities=[MonumentDetail::class], version=1, exportSchema=true)
abstract class MonumentDatabase : RoomDatabase() {
    abstract fun monuments(): MonumentDao
    companion object
}

@Suppress("KotlinNoActualForExpect")
expect object MonumentDatabaseConstructor : RoomDatabaseConstructor<MonumentDatabase> {
    override fun initialize(): MonumentDatabase
}
