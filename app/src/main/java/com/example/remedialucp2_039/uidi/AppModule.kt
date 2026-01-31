package com.example.remedialucp2_039.uidi

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideBookDatabase(@ApplicationContext context: Context): BookDatabase {
        return Room.databaseBuilder(
            context,
            BookDatabase::class.java,
            "university_library.db"
        )
            .addCallback(databaseCallback)
            .addMigrations(MIGRATION_1_2)
            .setQueryCallback({ sql, bindings ->
                Log.d("RoomQuery", "SQL: $sql, Bindings: $bindings")
            }, Executors.newSingleThreadExecutor())
            .build()
    }

    private val databaseCallback = object : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            // Initialize default categories
            CoroutineScope(Dispatchers.IO).launch {
                val database = provideBookDatabase(applicationContext)
                database.categoryDao().insert(
                    Category(
                        name = "Uncategorized",
                        description = "Books without category"
                    )
                )
            }
        }
    }

    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE books ADD COLUMN metadata TEXT")
        }
    }

    @Provides
    @Singleton
    fun provideBookRepository(
        database: BookDatabase,
        @IoDispatcher dispatcher: CoroutineDispatcher
    ): BookRepository {
        return BookRepository(
            database.bookDao(),
            database.categoryDao(),
            database.auditDao(),
            dispatcher
        )
    }

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
}