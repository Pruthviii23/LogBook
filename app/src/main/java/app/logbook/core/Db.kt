package app.logbook.core

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

// ---------------------------------------------------------------- Workouts

@Entity(tableName = "exercises", indices = [Index(value = ["name"], unique = true)])
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val muscleGroup: String,
)

/** One set. `day` is LocalDate.toEpochDay(); `createdAt` orders sets within a day. */
@Entity(
    tableName = "workout_sets",
    indices = [Index("day"), Index("exerciseId")],
    foreignKeys = [ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE)],
)
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val exerciseId: Long,
    val weightKg: Double,
    val reps: Int,
    val createdAt: Long,
)

data class ExerciseUsage(@Embedded val exercise: Exercise, val lastDay: Long?, val setCount: Int)
data class SetRow(@Embedded val set: WorkoutSet, val exerciseName: String, val muscleGroup: String)

@Dao
interface WorkoutDao {
    @Query(
        """SELECT e.*, MAX(s.day) AS lastDay, COUNT(s.id) AS setCount
           FROM exercises e LEFT JOIN workout_sets s ON s.exerciseId = e.id
           GROUP BY e.id ORDER BY lastDay IS NULL, lastDay DESC, e.name"""
    )
    fun exercisesByRecent(): Flow<List<ExerciseUsage>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun exercise(id: Long): Flow<Exercise?>

    @Query("SELECT * FROM exercises WHERE name = :name LIMIT 1")
    suspend fun exerciseByName(name: String): Exercise?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExercise(e: Exercise): Long

    @Query(
        """SELECT s.*, e.name AS exerciseName, e.muscleGroup AS muscleGroup
           FROM workout_sets s JOIN exercises e ON e.id = s.exerciseId
           WHERE s.day = :day ORDER BY s.createdAt, s.id"""
    )
    fun setsForDay(day: Long): Flow<List<SetRow>>

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exerciseId ORDER BY day DESC, createdAt, id")
    fun setsForExercise(exerciseId: Long): Flow<List<WorkoutSet>>

    @Insert suspend fun insertSet(s: WorkoutSet): Long
    @Insert suspend fun insertSets(s: List<WorkoutSet>)
    @Update suspend fun updateSet(s: WorkoutSet)
    @Delete suspend fun deleteSet(s: WorkoutSet)

    @Query(
        """SELECT s.*, e.name AS exerciseName, e.muscleGroup AS muscleGroup
           FROM workout_sets s JOIN exercises e ON e.id = s.exerciseId ORDER BY s.day, s.createdAt, s.id"""
    )
    suspend fun allSets(): List<SetRow>

    @Query("SELECT * FROM exercises ORDER BY name") suspend fun allExercises(): List<Exercise>
}

// ---------------------------------------------------------------- Food

/**
 * A food in your library. Nutrition is given for `per` of `unit`:
 * per 100 g / 100 ml for things you weigh, per 1 piece / serving for things you count.
 */
@Entity(tableName = "foods", indices = [Index(value = ["name"], unique = true)])
data class Food(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val kind: String = "item",
    val per: Double,
    val unit: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double? = null,
    val fat: Double? = null,
    val fiber: Double? = null,
    val defaultAmount: Double,
    val notes: String = "",
) {
    fun scaled(amount: Double): Macros {
        val f = amount / per
        return Macros(kcal * f, protein * f, carbs?.times(f), fat?.times(f))
    }
}

data class Macros(val kcal: Double, val protein: Double, val carbs: Double?, val fat: Double?)

/**
 * One thing eaten. Nutrition is copied in when logged, so editing a food later
 * never rewrites what you already ate.
 */
@Entity(tableName = "food_entries", indices = [Index("day"), Index("foodId")])
data class FoodEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val createdAt: Long,
    val foodId: Long?,
    val name: String,
    val amount: Double,
    val unit: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double?,
    val fat: Double?,
)

data class FoodUsage(@Embedded val food: Food, val uses: Int, val lastUsed: Long?)
data class DayTotal(val day: Long, val kcal: Double, val protein: Double)

@Dao
interface FoodDao {
    @Query(
        """SELECT f.*, COUNT(en.id) AS uses, MAX(en.createdAt) AS lastUsed
           FROM foods f LEFT JOIN food_entries en ON en.foodId = f.id
           GROUP BY f.id ORDER BY uses DESC, f.name"""
    )
    fun foodsByUse(): Flow<List<FoodUsage>>

    @Query("SELECT * FROM foods WHERE id = :id") suspend fun food(id: Long): Food?
    @Query("SELECT * FROM foods WHERE name = :name LIMIT 1") suspend fun foodByName(name: String): Food?
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertFood(f: Food): Long
    @Update suspend fun updateFood(f: Food)
    @Delete suspend fun deleteFood(f: Food)

    @Query("SELECT * FROM food_entries WHERE day = :day ORDER BY createdAt, id")
    fun entriesForDay(day: Long): Flow<List<FoodEntry>>

    @Query("SELECT day, SUM(kcal) AS kcal, SUM(protein) AS protein FROM food_entries WHERE day BETWEEN :from AND :to GROUP BY day")
    fun totals(from: Long, to: Long): Flow<List<DayTotal>>

    @Insert suspend fun insertEntry(e: FoodEntry): Long
    @Insert suspend fun insertEntries(e: List<FoodEntry>)
    @Update suspend fun updateEntry(e: FoodEntry)
    @Delete suspend fun deleteEntry(e: FoodEntry)

    @Query("SELECT * FROM foods ORDER BY name") suspend fun allFoods(): List<Food>
    @Query("SELECT * FROM food_entries ORDER BY day, createdAt, id") suspend fun allEntries(): List<FoodEntry>
}

// ---------------------------------------------------------------- Steps

/** Daily step total. source = "health_connect" or "import". */
@Entity(tableName = "step_days")
data class StepDay(@PrimaryKey val day: Long, val steps: Long, val source: String)

@Dao
interface StepsDao {
    @Query("SELECT * FROM step_days WHERE day BETWEEN :from AND :to ORDER BY day")
    fun range(from: Long, to: Long): Flow<List<StepDay>>

    @Query("SELECT * FROM step_days WHERE day BETWEEN :from AND :to")
    suspend fun rangeNow(from: Long, to: Long): List<StepDay>

    @Upsert suspend fun upsert(d: List<StepDay>)
    @Query("SELECT * FROM step_days ORDER BY day") suspend fun all(): List<StepDay>
}

// ---------------------------------------------------------------- Prefs (targets, seed marker)

@Entity(tableName = "prefs")
data class Pref(@PrimaryKey val key: String, val value: String)

@Dao
interface PrefsDao {
    @Query("SELECT * FROM prefs") fun all(): Flow<List<Pref>>
    @Query("SELECT value FROM prefs WHERE `key` = :key") suspend fun get(key: String): String?
    @Upsert suspend fun put(p: List<Pref>)
}

// ---------------------------------------------------------------- Database

@Database(
    entities = [Exercise::class, WorkoutSet::class, Food::class, FoodEntry::class, StepDay::class, Pref::class],
    version = 1,
    exportSchema = true,
)
abstract class LogbookDb : RoomDatabase() {
    abstract fun workouts(): WorkoutDao
    abstract fun food(): FoodDao
    abstract fun steps(): StepsDao
    abstract fun prefs(): PrefsDao

    companion object {
        fun open(context: Context): LogbookDb =
            Room.databaseBuilder(context, LogbookDb::class.java, "logbook.db").build()
    }
}
