package com.homeworkoutcoach.app.data

import com.homeworkoutcoach.app.data.memory.InMemoryAuthRepository
import com.homeworkoutcoach.app.data.memory.InMemoryBodyRepository
import com.homeworkoutcoach.app.data.memory.InMemoryBuildRepository
import com.homeworkoutcoach.app.data.memory.InMemorySettingsRepository
import com.homeworkoutcoach.app.data.memory.InMemoryTrainingRepository
import com.homeworkoutcoach.engine.Library
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/** Building time added by hand and the scroll minutes of past days, in the export file and in restore. */
class BuildExportTest {
    private val lib = Library.default
    private val now = 1_797_053_718_000L
    private val ist = ZoneOffset.ofHoursMinutes(5, 30)
    private val day = LocalDate.of(2026, 12, 11).toEpochDay()

    private class Phone {
        val settings = InMemorySettingsRepository(UserSettings(started = true, guest = true))
        val training = InMemoryTrainingRepository()
        val body = InMemoryBodyRepository()
        val build = InMemoryBuildRepository()
    }

    private fun exporter(p: Phone) = DataExporter(lib, p.settings, p.training, p.body, InMemoryAuthRepository(), ist, build = p.build)
    private fun importer(p: Phone) = DataImporter(p.settings, p.training, p.body, build = p.build)

    private suspend fun Phone.fill() {
        build.add(BuildEntry(0, day, "study", 60, now - 86_400_000))
        build.add(BuildEntry(0, day + 1, "work", 45, now))
        build.saveScrollDay(day, 25)
        build.saveScrollDay(day + 1, 13)
    }

    @Test
    fun buildingAndScrollDaysAreExportedReadably() = runTest {
        val p = Phone().also { it.fill() }
        val o = Json.parseToJsonElement(exporter(p).export("Wick", now).json).jsonObject
        val b = o.getValue("building").jsonArray.map { it.jsonObject }
        assertEquals(listOf("2026-12-11", "2026-12-12"), b.map { it.getValue("date").jsonPrimitive.content })
        assertEquals("study", b[0].getValue("area").jsonPrimitive.content)
        assertEquals("60", b[0].getValue("minutes").jsonPrimitive.content)
        val s = o.getValue("scrollDays").jsonArray.map { it.jsonObject }
        assertEquals("13", s[1].getValue("minutes").jsonPrimitive.content)
        assertEquals("15", o.getValue("format").jsonPrimitive.content)
    }

    @Test
    fun theyRoundTripThroughAnExportFile() = runTest {
        val p = Phone().also { it.fill() }
        val file = exporter(p).export("Wick", now).json
        val fresh = Phone()
        fresh.build.add(BuildEntry(0, day, "fit", 30, now)) // must go
        importer(fresh).restore((DataImport.read(lib, file) as ImportCheck.Ok).restore)
        assertEquals(p.build.entries().first().map { it.copy(id = 0) }, fresh.build.entries().first().map { it.copy(id = 0) })
        assertEquals(mapOf(day to 25, day + 1 to 13), fresh.build.scrollDays().first())
    }

    @Test
    fun anOlderFileLeavesThePhonesBuildingAlone() = runTest {
        val p = Phone()
        val file = exporter(p).export("Wick", now).json.replace("\"building\": [],", "").replace("\"scrollDays\": []", "\"x\": 0")
        val fresh = Phone().also { it.build.add(BuildEntry(0, day, "study", 30, now)) }
        importer(fresh).restore((DataImport.read(lib, file) as ImportCheck.Ok).restore)
        assertEquals(1, fresh.build.entries().first().size)
    }
}
