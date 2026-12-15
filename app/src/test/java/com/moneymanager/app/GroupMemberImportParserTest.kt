package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.domain.GroupMemberImportParser
import com.moneymanager.app.core.security.AccountVaultManager
import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.BootSnapshot
import com.moneymanager.app.core.security.BootStateProvider
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.SoftwareAesGcmKeyProvider
import com.moneymanager.app.core.storage.BackupManager
import com.moneymanager.app.core.storage.FileManager
import com.moneymanager.app.core.storage.SecureFileStorage
import com.moneymanager.app.core.storage.StorageRecoveryManager
import com.moneymanager.app.core.storage.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.charset.StandardCharsets
import javax.crypto.KeyGenerator

class GroupMemberImportParserTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender : SmsSender {
        override fun hasSendSmsPermission(): Boolean = true
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult =
            SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
    }

    private fun createRepo(): FinanceRepository {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val dispatchers = object : AppDispatchers {
            override val io = Dispatchers.IO
            override val default = Dispatchers.Default
            override val main = Dispatchers.Main
        }
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val storage = SecureFileStorage(FileManager(tempFolder.newFolder()), EncryptionManager(kp, json), json, dispatchers)
        val storageRepo = StorageRepository(storage)
        val recovery = StorageRecoveryManager(storage, dispatchers)
        val auth = AuthManager()
        val backup = BackupManager(storageRepo, storage, json, dispatchers)
        val bootProvider = object : BootStateProvider {
            override fun currentBootSnapshot() = BootSnapshot(bootCount = 1, bootEpochApproxMs = 1_000_000L)
        }
        return FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, FakeSmsSender())
    }

    @Test
    fun `demo xlsx and csv round trip preserves Bengali Unicode handles duplicates and bulk saves`() = runTest {
        // Real OOXML .xlsx round-trip for School
        val xlsxBytes = GroupMemberImportParser.buildDemoXlsxBytes("School")
        val parsedXlsx = GroupMemberImportParser.parseAuto("school_members_demo.xlsx", xlsxBytes, emptySet())
        assertEquals(3, parsedXlsx.validMembers.size)
        assertEquals(0, parsedXlsx.duplicateCount)
        assertEquals(0, parsedXlsx.errors.size)
        assertEquals("রাহিম শেখ", parsedXlsx.validMembers[2].name)
        assertEquals(120_000L, parsedXlsx.validMembers[2].amountMinorUnits)
        assertEquals("Class 5 - Roll 04", parsedXlsx.validMembers[2].note)

        // Demo CSV round-trip for Mess + duplicate detection + bad row error + scientific-notation phone
        val csvCustom = """
            Student Name,Mobile,Fee,Details
            Amit Roy,9.87654321E9,1500,"Class 7, Roll 2"
            Bad Phone,123,1000,Roll 3
            Dup Phone,9876543210,1200,Roll 4
            Sumit Das,9876543219.0,"₹2,000",Roll 5
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
        val parsedCsv = GroupMemberImportParser.parseAuto("students.csv", csvCustom, emptySet())
        assertEquals(2, parsedCsv.validMembers.size)
        assertEquals("9876543210", parsedCsv.validMembers[0].phoneNumber)
        assertEquals("9876543219", parsedCsv.validMembers[1].phoneNumber)
        assertEquals(200_000L, parsedCsv.validMembers[1].amountMinorUnits)
        assertEquals(1, parsedCsv.duplicateCount)
        assertEquals(1, parsedCsv.errors.size)

        // Atomic bulk import into repository + duplicate skip on re-import
        val repo = createRepo()
        repo.initializeSecurityState()
        repo.registerAccount("Admin", "9876500000", "pass123".toCharArray()).getOrThrow()
        val (added1, skipped1) = repo.bulkImportMessMembers(parsedXlsx.validMembers).getOrThrow()
        assertEquals(3, added1)
        assertEquals(0, skipped1)
        assertEquals(3, repo.snapshot.value.messData.members.size)

        val (added2, skipped2) = repo.bulkImportMessMembers(parsedXlsx.validMembers).getOrThrow()
        assertEquals(0, added2)
        assertEquals(3, skipped2)
        assertTrue(repo.snapshot.value.messData.members.any { it.name == "রাহিম শেখ" })
    }

    @Test
    fun `multiple groups block duplicates support dynamic key label fields and generate matching demo xlsx`() = runTest {
        val repo = createRepo()
        repo.initializeSecurityState()
        repo.registerAccount("Owner", "9876500001", "pass123".toCharArray()).getOrThrow()

        val schoolFields = listOf(
            com.moneymanager.app.core.model.GroupCustomField(key = "class_name", label = "Class", required = true),
            com.moneymanager.app.core.model.GroupCustomField(key = "roll_no", label = "Roll No", required = true),
            com.moneymanager.app.core.model.GroupCustomField(key = "father_name", label = "Father Name")
        )
        val school = repo.createCollectionGroup(
            groupName = "Class 6A",
            groupType = "School",
            defaultMonthlyAmountMinorUnits = 150_000L,
            receiveAccountId = null,
            reminderStartDay = 1,
            dueDayOfMonth = 5,
            repeatIntervalDays = 2,
            autoSmsEnabled = true,
            reminderMessageTemplate = "Hi {name} ({class_name}, Roll {roll_no}), pay {amount} for {mess}.",
            paidMessageTemplate = "Thanks {name}!",
            customFields = schoolFields
        ).getOrThrow()

        // Duplicate group name (case/space insensitive) MUST fail with clear message
        val dupRes = repo.createCollectionGroup(
            groupName = "  class  6a ",
            groupType = "Tuition",
            defaultMonthlyAmountMinorUnits = 100_000L,
            receiveAccountId = null,
            reminderStartDay = 1,
            dueDayOfMonth = 5,
            repeatIntervalDays = 1,
            autoSmsEnabled = false,
            reminderMessageTemplate = "",
            paidMessageTemplate = "",
            customFields = emptyList()
        )
        assertTrue("Duplicate group must be rejected", dupRes.isFailure)
        assertTrue(dupRes.exceptionOrNull()?.message.orEmpty().contains("already exists", ignoreCase = true))

        // Duplicate dynamic field key MUST fail
        val dupFieldRes = repo.createCollectionGroup(
            groupName = "Morning Batch",
            groupType = "Tuition",
            defaultMonthlyAmountMinorUnits = 100_000L,
            receiveAccountId = null,
            reminderStartDay = 1,
            dueDayOfMonth = 5,
            repeatIntervalDays = 1,
            autoSmsEnabled = false,
            reminderMessageTemplate = "",
            paidMessageTemplate = "",
            customFields = listOf(
                com.moneymanager.app.core.model.GroupCustomField(key = "batch", label = "Batch"),
                com.moneymanager.app.core.model.GroupCustomField(key = "batch", label = "Batch Name")
            )
        )
        assertTrue("Duplicate field key must be rejected", dupFieldRes.isFailure)

        // Second distinct group succeeds
        val hostel = repo.createCollectionGroup(
            groupName = "Boys Hostel",
            groupType = "Hostel",
            defaultMonthlyAmountMinorUnits = 350_000L,
            receiveAccountId = null,
            reminderStartDay = 1,
            dueDayOfMonth = 7,
            repeatIntervalDays = 3,
            autoSmsEnabled = true,
            reminderMessageTemplate = "Hi {name} (Room {room_no}), pay {amount}.",
            paidMessageTemplate = "Paid!",
            customFields = listOf(
                com.moneymanager.app.core.model.GroupCustomField(key = "room_no", label = "Room No", required = true)
            )
        ).getOrThrow()

        // Demo Excel (.xlsx) generated from School's dynamic fields round-trips cleanly & contains Field Guide sheet
        val xlsxBytes = GroupMemberImportParser.buildDemoXlsxBytesForGroup("School", schoolFields)
        val parsedDynamic = GroupMemberImportParser.parseAutoForGroup("class6a_demo.xlsx", xlsxBytes, emptySet(), schoolFields)
        assertEquals(3, parsedDynamic.validMembers.size)
        assertEquals(0, parsedDynamic.errors.size)
        assertEquals("Class 6", parsedDynamic.validMembers[0].customFieldValues["class_name"])
        assertEquals("12", parsedDynamic.validMembers[0].customFieldValues["roll_no"])
        assertEquals("S. Das", parsedDynamic.validMembers[0].customFieldValues["father_name"])
        assertEquals("রাহিম শেখ", parsedDynamic.validMembers[2].name)

        // Verify Field Guide sheet exists inside workbook
        val zipEntries = mutableSetOf<String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(xlsxBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                zipEntries.add(e.name)
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        assertTrue(zipEntries.contains("xl/worksheets/sheet2.xml"))

        // Missing required dynamic field in CSV produces explicit row error
        val missingReqCsv = """
            Name,Phone,Amount,Class,Roll No,Father Name
            Rina Pal,9876543222,1500,Class 6,,M. Pal
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)
        val reqErrResult = GroupMemberImportParser.parseAutoForGroup("bad.csv", missingReqCsv, emptySet(), schoolFields)
        assertEquals(0, reqErrResult.validMembers.size)
        assertEquals(1, reqErrResult.errors.size)
        assertTrue(reqErrResult.errors[0].reason.contains("Roll No"))

        // Bulk import into School group, then allow SAME phone in Boys Hostel (per-group isolation!)
        val (addedSchool, _) = repo.bulkImportMessMembers(parsedDynamic.validMembers, groupId = school.groupId).getOrThrow()
        assertEquals(3, addedSchool)
        val hostelMember = repo.saveMessMember(
            existingId = null,
            name = "Rahul Das",
            rawPhoneNumber = "9876543210",
            isFromContacts = false,
            monthlyAmountMinorUnits = 350_000L,
            roomOrNote = null,
            groupId = hostel.groupId,
            customFieldValues = mapOf("room_no" to "204")
        ).getOrThrow()
        assertEquals("204", hostelMember.customFieldValues["room_no"])

        // Dynamic placeholder rendering works in SMS templates
        val rendered = com.moneymanager.app.core.domain.MessMessageFormatter.renderMemberMessage(
            template = school.config.reminderMessageTemplate,
            memberName = "Rahul Das",
            messName = school.config.messName,
            amountMinorUnits = 150_000L,
            monthKey = "2026-12",
            dueDayOfMonth = 5,
            customFieldValues = parsedDynamic.validMembers[0].customFieldValues
        )
        assertTrue(rendered.contains("Class 6"))
        assertTrue(rendered.contains("Roll 12"))

        // Deleting Hostel removes only Hostel's members, leaving School untouched
        repo.deleteCollectionGroup(hostel.groupId).getOrThrow()
        assertTrue(repo.snapshot.value.messData.members.none { it.groupId == hostel.groupId })
        assertEquals(3, repo.snapshot.value.messData.members.count { it.groupId == school.groupId })
    }
}
