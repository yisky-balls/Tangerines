package com.yifeng.tangerines.data.remote

import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.WeightEntryEntity
import com.yifeng.tangerines.domain.model.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable
data class SheetsSyncOperation(
    val op: String, // UPSERT | DELETE
    @SerialName("log_id") val logId: String,
    val date: String,
    val time: String,
    val name: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val source: String,
    @SerialName("updated_at") val updatedAt: Long
)

@Serializable
data class SheetsWeightOperation(
    val date: String,
    @SerialName("weight_kg") val weightKg: Double,
    val note: String = "",
    @SerialName("updated_at") val updatedAt: Long
)

@Serializable
data class SheetsSyncRequest(
    val token: String = "",
    val action: String? = null,
    val operations: List<SheetsSyncOperation> = emptyList(),
    val weights: List<SheetsWeightOperation> = emptyList()
)

@Serializable
data class SheetsSyncResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val upserted: Int = 0,
    val deleted: Int = 0,
    @SerialName("weights_upserted") val weightsUpserted: Int = 0,
    val sheet: String? = null,
    val rows: Int? = null
)

class SheetsSyncClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun ping(endpointUrl: String, secretToken: String): Result<SheetsSyncResponse> {
        return postPayload(
            endpointUrl = endpointUrl,
            payload = SheetsSyncRequest(token = secretToken.trim(), action = "PING")
        )
    }

    suspend fun syncLogs(
        endpointUrl: String,
        secretToken: String,
        logs: List<MealLogEntity>,
        weights: List<WeightEntryEntity> = emptyList()
    ): Result<SheetsSyncResponse> {
        val ops = logs.map { log ->
            SheetsSyncOperation(
                op = if (log.isDeleted) "DELETE" else "UPSERT",
                logId = log.id,
                date = log.dateIso,
                time = DateUtils.formatTime(log.timestamp),
                name = log.foodName,
                grams = log.grams,
                kcal = log.kcal,
                protein = log.protein,
                carbs = log.carbs,
                fat = log.fat,
                source = log.source,
                updatedAt = log.updatedAt
            )
        }
        val weightOps = weights.map { w ->
            SheetsWeightOperation(
                date = w.dateIso,
                weightKg = w.weightKg,
                note = w.note,
                updatedAt = w.updatedAt
            )
        }
        return postPayload(
            endpointUrl = endpointUrl,
            payload = SheetsSyncRequest(
                token = secretToken.trim(),
                operations = ops,
                weights = weightOps
            )
        )
    }

    internal fun serializeRequest(payload: SheetsSyncRequest): String {
        return TangerinesJson.encodeToString(SheetsSyncRequest.serializer(), payload)
    }

    private suspend fun postPayload(
        endpointUrl: String,
        payload: SheetsSyncRequest
    ): Result<SheetsSyncResponse> = withContext(Dispatchers.IO) {
        val url = endpointUrl.trim()
        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("URL Apps Script non configurato."))
        }
        if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("URL Apps Script non valido: deve iniziare con https://script.google.com/...")
            )
        }

        val bodyBytes = serializeRequest(payload).toRequestBody(JSON_MEDIA_TYPE)
        var lastError: Throwable? = null

        for (attempt in 0..1) {
            val request = Request.Builder()
                .url(url)
                .addHeader("Content-Type", "application/json")
                .post(bodyBytes)
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val err = IOException("HTTP ${response.code}: ${raw.take(180)}")
                        if (response.code >= 500 && attempt == 0) {
                            lastError = err
                        } else {
                            return@withContext Result.failure(err)
                        }
                    } else {
                        val parsed = runCatching {
                            TangerinesJson.decodeFromString<SheetsSyncResponse>(raw)
                        }.getOrElse {
                            return@withContext Result.failure(
                                IOException("Risposta non JSON dall'endpoint Apps Script (verifica accesso 'Chiunque').")
                            )
                        }
                        return@withContext if (parsed.ok) {
                            Result.success(parsed)
                        } else {
                            Result.failure(IOException(parsed.error ?: "Errore sconosciuto da Apps Script"))
                        }
                    }
                }
            } catch (e: IOException) {
                if (attempt == 0) {
                    lastError = e
                } else {
                    return@withContext Result.failure(e)
                }
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }

            delay(800L)
        }

        Result.failure(lastError ?: IOException("Errore di rete durante il sync Google Sheets."))
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

object AppsScriptTemplate {
    val CODE_GS: String = """
const SHEET_NAME = 'TangerinesLog';
const WEIGHT_SHEET_NAME = 'Weight Tracking';
const SECRET_TOKEN = ''; // Opzionale: imposta lo stesso token nelle Impostazioni dell'app

const HEADERS = [
  'LogId', 'Date', 'Time', 'Food', 'Grams',
  'Kcal', 'Protein', 'Carbs', 'Fat', 'Source', 'UpdatedAt'
];

function doPost(e) {
  const lock = LockService.getScriptLock();
  try {
    lock.waitLock(15000);
    const raw = (e && e.postData && e.postData.contents) ? e.postData.contents : '{}';
    const payload = JSON.parse(raw);

    if (SECRET_TOKEN && payload.token !== SECRET_TOKEN) {
      return jsonResponse({ ok: false, error: 'Unauthorized: token non valido' });
    }

    if (payload.action === 'PING') {
      const sheet = getOrCreateSheet();
      return jsonResponse({
        ok: true,
        message: 'Connessione Tangerines attiva',
        sheet: sheet.getName(),
        rows: Math.max(0, sheet.getLastRow() - 1)
      });
    }

    const operations = Array.isArray(payload.operations) ? payload.operations : [];
    const sheet = getOrCreateSheet();
    const indexMap = buildLogIdRowMap(sheet);
    let upserted = 0, deleted = 0;

    for (let i = 0; i < operations.length; i++) {
      const op = operations[i];
      const logId = String(op.log_id || '');
      if (!logId) continue;

      if (op.op === 'DELETE') {
        const rowNum = indexMap[logId];
        if (rowNum) {
          sheet.deleteRow(rowNum);
          Object.keys(indexMap).forEach(function(k) {
            if (indexMap[k] > rowNum) indexMap[k] = indexMap[k] - 1;
          });
          delete indexMap[logId];
          deleted++;
        }
      } else {
        const rowValues = [
          logId, op.date || '', op.time || '', op.name || '',
          Number(op.grams || 0), Number(op.kcal || 0),
          Number(op.protein || 0), Number(op.carbs || 0), Number(op.fat || 0),
          op.source || 'estimated',
          op.updated_at ? new Date(Number(op.updated_at)).toISOString() : new Date().toISOString()
        ];
        const existingRow = indexMap[logId];
        if (existingRow) {
          sheet.getRange(existingRow, 1, 1, HEADERS.length).setValues([rowValues]);
        } else {
          sheet.appendRow(rowValues);
          indexMap[logId] = sheet.getLastRow();
        }
        upserted++;
      }
    }

    const weights = Array.isArray(payload.weights) ? payload.weights : [];
    let weightsUpserted = 0;
    if (weights.length > 0) {
      weightsUpserted = syncWeightRows(weights);
    }

    return jsonResponse({ ok: true, upserted: upserted, deleted: deleted, weights_upserted: weightsUpserted });
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err) });
  } finally {
    try { lock.releaseLock(); } catch (_) {}
  }
}

function doGet() {
  return jsonResponse({ ok: true, service: 'Tangerines Sheets Sync' });
}

function getOrCreateSheet() {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  let sheet = ss.getSheetByName(SHEET_NAME);
  if (!sheet) {
    sheet = ss.insertSheet(SHEET_NAME);
    sheet.appendRow(HEADERS);
    sheet.setFrozenRows(1);
    sheet.getRange(1, 1, 1, HEADERS.length).setFontWeight('bold');
  } else if (sheet.getLastRow() === 0) {
    sheet.appendRow(HEADERS);
    sheet.setFrozenRows(1);
    sheet.getRange(1, 1, 1, HEADERS.length).setFontWeight('bold');
  }
  return sheet;
}

function buildLogIdRowMap(sheet) {
  const map = {};
  const lastRow = sheet.getLastRow();
  if (lastRow <= 1) return map;
  const ids = sheet.getRange(2, 1, lastRow - 1, 1).getValues();
  for (let i = 0; i < ids.length; i++) {
    const id = String(ids[i][0] || '').trim();
    if (id) map[id] = i + 2;
  }
  return map;
}

function syncWeightRows(weights) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  let ws = ss.getSheetByName(WEIGHT_SHEET_NAME);
  if (!ws) {
    ws = ss.insertSheet(WEIGHT_SHEET_NAME);
    ws.appendRow(['Date', 'Weight (kg)', '7-Day Avg Weight', 'Total Kcal', 'Protein (g)', 'Carbs (g)', 'Fat (g)', 'What I Ate / Notes', 'Historical Kcal']);
    ws.setFrozenRows(1);
  }
  const lastRow = ws.getLastRow();
  const dateMap = {};
  if (lastRow > 1) {
    const vals = ws.getRange(2, 1, lastRow - 1, 1).getValues();
    for (let i = 0; i < vals.length; i++) {
      const cell = vals[i][0];
      const key = cell instanceof Date
        ? Utilities.formatDate(cell, Session.getScriptTimeZone(), 'yyyy-MM-dd')
        : String(cell || '').trim();
      if (key) dateMap[key] = i + 2;
    }
  }
  let count = 0;
  for (let i = 0; i < weights.length; i++) {
    const w = weights[i];
    const d = String(w.date || '').trim();
    if (!d) continue;
    const rowIdx = dateMap[d];
    if (rowIdx) {
      ws.getRange(rowIdx, 2).setValue(Number(w.weight_kg));
    } else {
      const nextRow = ws.getLastRow() + 1;
      ws.getRange(nextRow, 1, 1, 2).setValues([[d, Number(w.weight_kg)]]);
      dateMap[d] = nextRow;
    }
    count++;
  }
  return count;
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
""".trimIndent()
}
