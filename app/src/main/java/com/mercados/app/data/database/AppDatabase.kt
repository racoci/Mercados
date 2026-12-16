package com.mercados.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mercados.app.data.dao.*
import com.mercados.app.data.entity.catalog.*
import com.mercados.app.data.entity.fiscal.*
import com.mercados.app.data.entity.pricing.*
import com.mercados.app.data.entity.provenance.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        // Fiscal
        ReceiptEntity::class,
        IssuerEntity::class,
        ConsumerEntity::class,
        AddressEntity::class,
        PaymentEntity::class,
        ReceiptEventEntity::class,
        ImportSourceEntity::class,
        RawDocumentEntity::class,
        ReceiptItemEntity::class,
        ItemTaxEntity::class,
        ReceiptTaxSummaryEntity::class,

        // Catalog
        StoreEntity::class,
        StoreChainEntity::class,
        ProductCategoryEntity::class,
        ProductEntity::class,
        ProductAliasEntity::class,
        UnitEntity::class,
        UnitConversionEntity::class,

        // Pricing
        PriceObservationEntity::class,
        PriceAdjustmentEntity::class,
        ProductPackageEntity::class,
        PriceTargetEntity::class,

        // Provenance
        ProductMatchReviewEntity::class,
        DataQualityIssueEntity::class,
        ProductIdentityHistoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun receiptDao(): ReceiptDao
    abstract fun storeDao(): StoreDao
    abstract fun productDao(): ProductDao
    abstract fun priceObservationDao(): PriceObservationDao
    abstract fun backupDao(): BackupDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipt ADD COLUMN sourceUrl TEXT")
                db.execSQL("ALTER TABLE receipt ADD COLUMN savedHtmlPath TEXT")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE receipt ADD COLUMN lastScannedAt TEXT")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mercados.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Popula unidades padrão de medida no primeiro boot
                            CoroutineScope(Dispatchers.IO).launch {
                                populateDefaultUnits(getInstance(context))
                            }
                        }
                    })
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun populateDefaultUnits(database: AppDatabase) {
            val productDao = database.productDao()
            val kgId = productDao.insertUnit(
                UnitEntity(code = "kg", name = "Quilograma", dimension = "mass", canonicalCode = "kg")
            )
            val gId = productDao.insertUnit(
                UnitEntity(code = "g", name = "Grama", dimension = "mass", canonicalCode = "kg")
            )
            val lId = productDao.insertUnit(
                UnitEntity(code = "l", name = "Litro", dimension = "volume", canonicalCode = "l")
            )
            val mlId = productDao.insertUnit(
                UnitEntity(code = "ml", name = "Mililitro", dimension = "volume", canonicalCode = "l")
            )
            val unId = productDao.insertUnit(
                UnitEntity(code = "un", name = "Unidade", dimension = "count", canonicalCode = "un")
            )
            productDao.insertUnit(
                UnitEntity(code = "cx", name = "Caixa", dimension = "count", canonicalCode = "un")
            )
            productDao.insertUnit(
                UnitEntity(code = "pc", name = "Pacote", dimension = "count", canonicalCode = "un")
            )

            // Conversões: 1 kg = 1000 g; 1 g = 0.001 kg
            if (kgId > 0 && gId > 0) {
                productDao.insertConversion(
                    UnitConversionEntity(fromUnitId = gId, toUnitId = kgId, multiplier = "0.001", conversionType = "exact")
                )
                productDao.insertConversion(
                    UnitConversionEntity(fromUnitId = kgId, toUnitId = gId, multiplier = "1000", conversionType = "exact")
                )
            }
            // Conversões: 1 l = 1000 ml; 1 ml = 0.001 l
            if (lId > 0 && mlId > 0) {
                productDao.insertConversion(
                    UnitConversionEntity(fromUnitId = mlId, toUnitId = lId, multiplier = "0.001", conversionType = "exact")
                )
                productDao.insertConversion(
                    UnitConversionEntity(fromUnitId = lId, toUnitId = mlId, multiplier = "1000", conversionType = "exact")
                )
            }
        }
    }
}
