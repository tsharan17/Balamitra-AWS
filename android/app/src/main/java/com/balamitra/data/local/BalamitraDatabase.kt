package com.balamitra.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.balamitra.privacy.KeystoreVault
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        ChildEntity::class,
        GrowthObservationEntity::class,
        NutritionObservationEntity::class,
        DevelopmentObservationEntity::class,
        ActivityEntity::class,
        ActivityAttemptEntity::class,
        MaterialInventoryEntity::class,
        WorkerOverrideLogEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class BalamitraDatabase : RoomDatabase() {
    abstract fun childDao(): ChildDao
    abstract fun observationDao(): ObservationDao
    abstract fun activityDao(): ActivityDao
    abstract fun activityAttemptDao(): ActivityAttemptDao
    abstract fun materialDao(): MaterialDao
    abstract fun workerOverrideDao(): WorkerOverrideDao

    companion object {
        private const val LEGACY_PLAINTEXT_DB = "balamitra.db"
        const val DB_NAME = "balamitra_secure.db"

        /**
         * v5 -> v6: drop the Aadhaar column, add age in months, a random pseudonymous id and
         * script variants of the name (used only for on-device masking).
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE children DROP COLUMN aadhaarLast4")
                db.execSQL("ALTER TABLE children ADD COLUMN ageMonths INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE children SET ageMonths = ageYears * 12")
                db.execSQL("ALTER TABLE children ADD COLUMN pid TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE children SET pid = 'p_' || lower(hex(randomblob(4)))")
                db.execSQL("ALTER TABLE children ADD COLUMN nameTe TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE children ADD COLUMN nameHi TEXT NOT NULL DEFAULT ''")
            }
        }
        val ALL_MIGRATIONS = arrayOf<Migration>(MIGRATION_5_6)

        @Volatile
        private var INSTANCE: BalamitraDatabase? = null

        fun getInstance(context: Context): BalamitraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun build(app: Context): BalamitraDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = KeystoreVault(app).databasePassphrase()
            encryptLegacyDatabaseIfPresent(app, passphrase)
            return Room.databaseBuilder(app, BalamitraDatabase::class.java, DB_NAME)
                .openHelperFactory(SupportOpenHelperFactory(passphrase.toByteArray(Charsets.UTF_8)))
                .addMigrations(*ALL_MIGRATIONS)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Reference data only (activities, materials). No children are created here.
                        CoroutineScope(Dispatchers.IO).launch {
                            val database = getInstance(app)
                            database.activityDao().insertActivities(SeedData.activities)
                            database.materialDao().insertMaterials(SeedData.materials)
                        }
                    }
                })
                .build()
        }

        /**
         * Earlier builds kept an unencrypted "balamitra.db". If it exists, copy it into the new
         * encrypted file with sqlcipher_export (keeping its schema version so Room's migrations
         * run next), then delete the plaintext file.
         */
        private fun encryptLegacyDatabaseIfPresent(app: Context, passphrase: String) {
            val legacy = app.getDatabasePath(LEGACY_PLAINTEXT_DB)
            val target = app.getDatabasePath(DB_NAME)
            if (!legacy.exists() || target.exists()) return
            val db = SQLiteDatabase.openDatabase(legacy.absolutePath, "", null, SQLiteDatabase.OPEN_READWRITE, null)
            try {
                val version = db.version
                db.execSQL("ATTACH DATABASE ? AS encrypted KEY ?", arrayOf<Any>(target.absolutePath, passphrase))
                db.rawExecSQL("SELECT sqlcipher_export('encrypted')")
                db.execSQL("PRAGMA encrypted.user_version = $version")
                db.execSQL("DETACH DATABASE encrypted")
            } finally {
                db.close()
            }
            app.deleteDatabase(LEGACY_PLAINTEXT_DB)
        }
    }
}
