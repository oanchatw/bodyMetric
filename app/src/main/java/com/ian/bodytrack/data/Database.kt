package com.ian.bodytrack.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyDao {
    // ---------- 皮尺量測 ----------
    @Query("SELECT * FROM measurements ORDER BY epochDay ASC, id ASC")
    fun measurements(): Flow<List<Measurement>>

    @Query("SELECT * FROM measurements ORDER BY epochDay ASC, id ASC")
    suspend fun measurementsOnce(): List<Measurement>

    @Upsert
    suspend fun upsertMeasurement(m: Measurement): Long

    @Delete
    suspend fun deleteMeasurement(m: Measurement)

    @Query("DELETE FROM measurements")
    suspend fun clearMeasurements()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurements(list: List<Measurement>)

    // ---------- 脂肪夾 ----------
    @Query("SELECT * FROM skinfolds ORDER BY epochDay ASC, id ASC")
    fun skinfolds(): Flow<List<Skinfold>>

    @Query("SELECT * FROM skinfolds ORDER BY epochDay ASC, id ASC")
    suspend fun skinfoldsOnce(): List<Skinfold>

    @Upsert
    suspend fun upsertSkinfold(s: Skinfold): Long

    @Delete
    suspend fun deleteSkinfold(s: Skinfold)

    @Query("DELETE FROM skinfolds")
    suspend fun clearSkinfolds()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSkinfolds(list: List<Skinfold>)

    // ---------- 體組成 ----------
    @Query("SELECT * FROM body_comp ORDER BY timestamp ASC")
    fun bodyComp(): Flow<List<BodyComp>>

    @Query("SELECT * FROM body_comp ORDER BY timestamp ASC")
    suspend fun bodyCompOnce(): List<BodyComp>

    @Query("SELECT MAX(timestamp) FROM body_comp WHERE source IS NOT NULL AND source != 'omron_csv'")
    suspend fun latestHealthConnectTimestamp(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyComp(list: List<BodyComp>)

    @Query("DELETE FROM body_comp")
    suspend fun clearBodyComp()

    // ---------- 骨架 ----------
    @Query("SELECT * FROM frame_profile WHERE id = 1")
    fun frame(): Flow<FrameProfile?>

    @Query("SELECT * FROM frame_profile WHERE id = 1")
    suspend fun frameOnce(): FrameProfile?

    @Upsert
    suspend fun upsertFrame(f: FrameProfile)

    // ---------- 重訓 ----------
    @Query("SELECT * FROM workout_sets ORDER BY epochDay ASC, createdAt ASC")
    fun workoutSets(): Flow<List<WorkoutSet>>

    @Query("SELECT * FROM workout_sets ORDER BY epochDay ASC, createdAt ASC")
    suspend fun workoutSetsOnce(): List<WorkoutSet>

    @Upsert
    suspend fun upsertSet(s: WorkoutSet): Long

    @Delete
    suspend fun deleteSet(s: WorkoutSet)

    @Query("DELETE FROM workout_sets")
    suspend fun clearSets()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSets(list: List<WorkoutSet>)

    @Query("SELECT * FROM custom_exercises ORDER BY nameZh ASC")
    fun customExercises(): Flow<List<CustomExercise>>

    @Query("SELECT * FROM custom_exercises")
    suspend fun customExercisesOnce(): List<CustomExercise>

    @Upsert
    suspend fun upsertCustomExercise(e: CustomExercise)

    @Delete
    suspend fun deleteCustomExercise(e: CustomExercise)

    @Query("DELETE FROM custom_exercises")
    suspend fun clearCustomExercises()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomExercises(list: List<CustomExercise>)

    @Query("SELECT * FROM exercise_photos")
    fun exercisePhotos(): Flow<List<ExercisePhoto>>

    @Query("SELECT * FROM exercise_photos")
    suspend fun exercisePhotosOnce(): List<ExercisePhoto>

    @Upsert
    suspend fun upsertPhoto(p: ExercisePhoto)

    @Query("DELETE FROM exercise_photos WHERE exerciseId = :id")
    suspend fun deletePhoto(id: String)

    @Query("DELETE FROM exercise_photos")
    suspend fun clearPhotos()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhotos(list: List<ExercisePhoto>)

    // ---------- 進度照片 ----------
    @Query("SELECT * FROM progress_photos ORDER BY epochDay ASC, id ASC")
    fun progressPhotos(): Flow<List<ProgressPhoto>>

    @Query("SELECT * FROM progress_photos ORDER BY epochDay ASC, id ASC")
    suspend fun progressPhotosOnce(): List<ProgressPhoto>

    @Upsert
    suspend fun upsertProgressPhoto(p: ProgressPhoto): Long

    @Delete
    suspend fun deleteProgressPhoto(p: ProgressPhoto)

    @Query("DELETE FROM progress_photos")
    suspend fun clearProgressPhotos()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProgressPhotos(list: List<ProgressPhoto>)

    // ---------- InBody ----------
    @Query("SELECT * FROM inbody ORDER BY epochDay ASC, id ASC")
    fun inbody(): Flow<List<InBodyRecord>>

    @Query("SELECT * FROM inbody ORDER BY epochDay ASC, id ASC")
    suspend fun inbodyOnce(): List<InBodyRecord>

    @Upsert
    suspend fun upsertInBody(r: InBodyRecord): Long

    @Delete
    suspend fun deleteInBody(r: InBodyRecord)

    @Query("DELETE FROM inbody")
    suspend fun clearInBody()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInBody(list: List<InBodyRecord>)
}

/** v1 → v2：新增脂肪夾、重訓、自訂動作、動作照片，以及 body_comp.source、frame_profile.birthYear。 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `body_comp` ADD COLUMN `source` TEXT")
        db.execSQL("ALTER TABLE `measurements` ADD COLUMN `waistMax` REAL")
        db.execSQL("ALTER TABLE `frame_profile` ADD COLUMN `birthYear` INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `skinfolds` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`chest` REAL, `abdomen` REAL, `thigh` REAL, `triceps` REAL, `subscapular` REAL, " +
                "`suprailiac` REAL, `midaxillary` REAL, `suprapubic` REAL, `note` TEXT)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `workout_sets` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`exerciseId` TEXT NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, " +
                "`rir` INTEGER, `warmup` INTEGER NOT NULL, `note` TEXT, `createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `custom_exercises` (" +
                "`id` TEXT NOT NULL, `nameZh` TEXT NOT NULL, `nameEn` TEXT NOT NULL, `muscleGroup` TEXT NOT NULL, " +
                "`equipment` TEXT NOT NULL, `primaryMuscles` TEXT NOT NULL, `synergists` TEXT NOT NULL, " +
                "`antagonists` TEXT NOT NULL, `cues` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `progress_photos` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`angle` TEXT NOT NULL, `uri` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `inbody` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`weight` REAL, `smm` REAL, `bfm` REAL, `pbf` REAL, `ffm` REAL, `bmi` REAL, `vfa` REAL, `bmr` REAL, `tbw` REAL, `icw` REAL, `ecw` REAL, `ecwRatio` REAL, `protein` REAL, `mineral` REAL, `phaseAngle` REAL, `score` REAL, `leanRA` REAL, `leanLA` REAL, `leanTrunk` REAL, `leanRL` REAL, `leanLL` REAL, `fatRA` REAL, `fatLA` REAL, `fatTrunk` REAL, `fatRL` REAL, `fatLL` REAL, `note` TEXT)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `exercise_photos` (" +
                "`exerciseId` TEXT NOT NULL, `uri` TEXT NOT NULL, PRIMARY KEY(`exerciseId`))"
        )
    }
}

/** v2 → v3：新增進度照片與 InBody（供已安裝早期 v2 測試版的手機升級）。 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `progress_photos` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`angle` TEXT NOT NULL, `uri` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `inbody` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `epochDay` INTEGER NOT NULL, " +
                "`weight` REAL, `smm` REAL, `bfm` REAL, `pbf` REAL, `ffm` REAL, `bmi` REAL, `vfa` REAL, `bmr` REAL, `tbw` REAL, `icw` REAL, `ecw` REAL, `ecwRatio` REAL, `protein` REAL, `mineral` REAL, `phaseAngle` REAL, `score` REAL, `leanRA` REAL, `leanLA` REAL, `leanTrunk` REAL, `leanRL` REAL, `leanLL` REAL, `fatRA` REAL, `fatLA` REAL, `fatTrunk` REAL, `fatRL` REAL, `fatLL` REAL, `note` TEXT)"
        )
    }
}

@Database(
    entities = [
        Measurement::class, BodyComp::class, FrameProfile::class,
        Skinfold::class, WorkoutSet::class, CustomExercise::class, ExercisePhoto::class,
        ProgressPhoto::class, InBodyRecord::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): BodyDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "bodytrack.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
    }
}
