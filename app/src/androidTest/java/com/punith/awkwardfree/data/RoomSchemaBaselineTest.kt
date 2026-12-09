package com.punith.awkwardfree.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomSchemaBaselineTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val name = "room-schema-baseline-test"

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, DueDatabase::class.java)

    @Test
    fun exportedVersionOneSchemaOpensWithoutDestructiveMigration() {
        helper.createDatabase(name, 1).use { database ->
            database.execSQL("INSERT INTO imported_owners(owner) VALUES('schema-test')")
        }
        val database = Room.databaseBuilder(instrumentation.targetContext, DueDatabase::class.java, name).build()
        try {
            assertEquals(1, database.dues().imported("schema-test"))
        } finally {
            database.close()
            instrumentation.targetContext.deleteDatabase(name)
        }
    }
}
