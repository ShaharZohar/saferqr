package com.saferqr.app.data.repository

import com.saferqr.app.data.local.ScanHistoryDao
import com.saferqr.app.data.local.ScanHistoryEntity
import com.saferqr.app.data.network.RedirectUnroller
import com.saferqr.app.domain.model.BarcodeFormatType
import com.saferqr.app.domain.model.InspectionResult
import com.saferqr.app.domain.model.PayloadCategory
import com.saferqr.app.domain.model.RiskLevel
import com.saferqr.app.domain.model.UnrollResult
import com.saferqr.app.domain.parser.PayloadParser
import com.saferqr.app.domain.security.SecurityAnalyzer
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HistoryRepository(
    private val dao: ScanHistoryDao,
    private val unroller: RedirectUnroller = RedirectUnroller(),
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeHistory(): Flow<List<ScanHistoryEntity>> = dao.observeAll()

    suspend fun saveInspection(result: InspectionResult): Long {
        val existing = dao.findLatestByRawPayload(result.rawPayload)
        if (existing != null) {
            dao.updateTimestamp(existing.id, System.currentTimeMillis())
            return existing.id
        }

        val entity = ScanHistoryEntity(
            rawPayload = result.rawPayload,
            formatName = result.format.name,
            payloadType = result.parsed.typeLabel,
            title = result.parsed.displayTitle,
            subtitle = result.parsed.displaySubtitle,
            categoryName = result.suggestedCategory.name,
            riskLevelName = result.security.riskLevel.name,
            resolvedFinalUrl = result.unrollResult?.finalUrl,
            redirectChainJson = result.unrollResult?.let { json.encodeToString(it) },
        )
        return dao.insert(entity)
    }

    suspend fun unrollUrl(url: String, historyId: Long? = null, currentInspection: InspectionResult? = null): UnrollResult {
        val result = unroller.unroll(url)
        if (historyId != null && currentInspection != null) {
            val updatedAssessment = SecurityAnalyzer.analyze(
                payload = currentInspection.parsed,
                rawPayload = currentInspection.rawPayload,
                unrollResult = result,
            )
            dao.updateUnrollResult(
                id = historyId,
                finalUrl = result.finalUrl,
                chainJson = json.encodeToString(result),
                riskLevelName = updatedAssessment.riskLevel.name,
            )
        }
        return result
    }

    fun reconstructInspection(entity: ScanHistoryEntity): InspectionResult {
        val format = runCatching { BarcodeFormatType.valueOf(entity.formatName) }
            .getOrDefault(BarcodeFormatType.UNKNOWN)
        val base = PayloadParser.inspect(entity.rawPayload, format)
        val savedUnroll = entity.redirectChainJson?.let { rawJson ->
            runCatching { json.decodeFromString<UnrollResult>(rawJson) }.getOrNull()
        }
        val category = runCatching { PayloadCategory.valueOf(entity.categoryName) }
            .getOrDefault(base.suggestedCategory)
        val security = SecurityAnalyzer.analyze(base.parsed, entity.rawPayload, savedUnroll)
        return base.copy(
            suggestedCategory = category,
            security = security,
            unrollResult = savedUnroll,
        )
    }

    suspend fun togglePinned(id: Long) = dao.togglePinned(id)

    suspend fun updateMetadata(id: Long, title: String, category: PayloadCategory, notes: String) {
        dao.updateMetadata(id, title.trim(), category.name, notes.trim())
    }

    suspend fun deleteEntry(id: Long) = dao.deleteById(id)

    suspend fun clearUnpinned() = dao.clearUnpinned()

    fun parseRiskLevel(name: String): RiskLevel =
        runCatching { RiskLevel.valueOf(name) }.getOrDefault(RiskLevel.SAFE)

    fun parseCategory(name: String): PayloadCategory =
        runCatching { PayloadCategory.valueOf(name) }.getOrDefault(PayloadCategory.OTHER)
}
