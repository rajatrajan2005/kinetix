package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.CycleDao
import com.example.data.local.dao.ExerciseDao
import com.example.data.local.dao.NutritionDao
import com.example.data.local.dao.ProgressPhotoDao
import com.example.data.local.dao.SplitDao
import com.example.data.local.dao.StepDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.dao.WaterDao
import com.example.data.local.dao.WorkoutDao
import com.example.data.local.entity.CycleLogEntity
import com.example.data.local.entity.EverydayDietItemEntity
import com.example.data.local.entity.ExerciseEntity
import com.example.data.local.entity.ExerciseOverrideEntity
import com.example.data.local.entity.FoodItemCacheEntity
import com.example.data.local.entity.FoodLogEntity
import com.example.data.local.entity.GoalRepProfileEntity
import com.example.data.local.entity.ProgressPhotoEntity
import com.example.data.local.entity.SplitDayEntity
import com.example.data.local.entity.SplitExerciseEntity
import com.example.data.local.entity.SplitSetTemplateEntity
import com.example.data.local.entity.StepRecordEntity
import com.example.data.local.entity.UserProfileEntity
import com.example.data.local.entity.WaterLogEntity
import com.example.data.local.entity.WaterScheduleStateEntity
import com.example.data.local.entity.WorkoutSessionEntity
import com.example.data.local.entity.WorkoutSetEntity

@Database(
    entities = [
        ExerciseEntity::class,
        ExerciseOverrideEntity::class,
        GoalRepProfileEntity::class,
        UserProfileEntity::class,
        SplitDayEntity::class,
        SplitExerciseEntity::class,
        SplitSetTemplateEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class,
        FoodItemCacheEntity::class,
        FoodLogEntity::class,
        EverydayDietItemEntity::class,
        WaterLogEntity::class,
        WaterScheduleStateEntity::class,
        StepRecordEntity::class,
        ProgressPhotoEntity::class,
        CycleLogEntity::class
    ],
    version = 6,
    exportSchema = true
)
abstract class KinetixDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun splitDao(): SplitDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun nutritionDao(): NutritionDao
    abstract fun waterDao(): WaterDao
    abstract fun stepDao(): StepDao
    abstract fun progressPhotoDao(): ProgressPhotoDao
    abstract fun cycleDao(): CycleDao

    companion object {
        private const val DB_NAME = "kinetix.db"
        private const val ASSET_DB_PATH = "databases/kinetix.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `displayName` TEXT NOT NULL DEFAULT 'Athlete'")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `profilePhotoPath` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `trackCycle` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `cycleLengthDays` INTEGER NOT NULL DEFAULT 28")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `periodLengthDays` INTEGER NOT NULL DEFAULT 5")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `progress_photos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `weekLabel` TEXT NOT NULL, `dateEpochDay` INTEGER NOT NULL, `filePath` TEXT NOT NULL, `weightKgSnapshot` REAL NOT NULL, `notes` TEXT NOT NULL, `createdAtEpochMs` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_progress_photos_dateEpochDay` ON `progress_photos` (`dateEpochDay`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cycle_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startDateEpochDay` INTEGER NOT NULL, `endDateEpochDay` INTEGER, `flowIntensity` TEXT NOT NULL, `symptomsCsv` TEXT NOT NULL, `notes` TEXT NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cycle_logs_startDateEpochDay` ON `cycle_logs` (`startDateEpochDay`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `sportType` TEXT NOT NULL DEFAULT 'NONE'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `targetSets` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `repMin` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `repMax` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `restSeconds` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `weightUnit` TEXT NOT NULL DEFAULT 'KG'")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `defaultRestSeconds` INTEGER NOT NULL DEFAULT 90")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `hapticsEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `reduceMotionEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `customKcalTarget` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `customProteinTargetG` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `split_days` ADD COLUMN `notes` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `split_days` ADD COLUMN `isRestDay` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `split_days` SET `isRestDay` = 1 WHERE LOWER(`name`) LIKE '%rest%' AND id NOT IN (SELECT DISTINCT splitDayId FROM `split_exercises`)")

                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `secondaryMusclesCsv` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `equipment` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `notes` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `supersetGroupId` TEXT")
                db.execSQL("ALTER TABLE `split_exercises` ADD COLUMN `isCustom` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `setType` TEXT NOT NULL DEFAULT 'WORKING'")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `targetRpe` REAL")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `tempo` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `workout_sets` ADD COLUMN `supersetGroupId` TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `split_sets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `splitExerciseId` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `setType` TEXT NOT NULL,
                        `targetReps` INTEGER NOT NULL,
                        `targetWeightKg` REAL NOT NULL,
                        `targetRpe` REAL,
                        `tempo` TEXT NOT NULL,
                        `done` INTEGER NOT NULL,
                        `actualReps` INTEGER NOT NULL,
                        `actualWeightKg` REAL NOT NULL,
                        FOREIGN KEY(`splitExerciseId`) REFERENCES `split_exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_split_sets_splitExerciseId` ON `split_sets` (`splitExerciseId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exercise_overrides` (
                        `exerciseId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `muscleGroup` TEXT NOT NULL,
                        `muscleHead` TEXT NOT NULL,
                        `secondaryMuscles` TEXT NOT NULL,
                        `equipment` TEXT NOT NULL,
                        `mechanic` TEXT NOT NULL,
                        `instructions` TEXT NOT NULL,
                        `defaultRestSeconds` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`exerciseId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `goal_rep_profiles` (
                        `goalKey` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `defaultSets` INTEGER NOT NULL,
                        `repMin` INTEGER NOT NULL,
                        `repMax` INTEGER NOT NULL,
                        `restSeconds` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        PRIMARY KEY(`goalKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `dietaryPreference` TEXT NOT NULL DEFAULT 'AUTO'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `everyday_diet_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `foodKey` TEXT NOT NULL,
                        `foodName` TEXT NOT NULL,
                        `mealSlot` TEXT NOT NULL,
                        `grams` REAL NOT NULL,
                        `kcal` INTEGER NOT NULL,
                        `proteinG` REAL NOT NULL,
                        `carbsG` REAL NOT NULL,
                        `fatG` REAL NOT NULL,
                        `servingSizeG` REAL NOT NULL,
                        `servingLabel` TEXT NOT NULL,
                        `isLocked` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_everyday_diet_items_sortOrder` ON `everyday_diet_items` (`sortOrder`)")
            }
        }

        @Volatile
        private var instance: KinetixDatabase? = null

        fun getInstance(context: Context): KinetixDatabase {
            return instance ?: synchronized(this) {
                instance ?: buildDatabase(context.applicationContext).also { instance = it }
            }
        }

        private fun buildDatabase(appContext: Context): KinetixDatabase {
            val builder = Room.databaseBuilder(
                appContext,
                KinetixDatabase::class.java,
                DB_NAME
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
            val hasAsset = runCatching {
                appContext.assets.open(ASSET_DB_PATH).use { true }
            }.getOrDefault(false)
            if (hasAsset) {
                builder.createFromAsset(ASSET_DB_PATH)
            }
            return builder.build()
        }
    }
}
