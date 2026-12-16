/**
 * Tangerines — Google Apps Script Micro-Endpoint per Sync Silenzioso su Google Sheets.
 *
 * Istruzioni di deploy (2 minuti):
 * 1. Apri il tuo Google Sheet (o creane uno nuovo).
 * 2. Menu: Estensioni -> Apps Script.
 * 3. Incolla questo file in Code.gs.
 * 4. (Opzionale ma consigliato) Imposta SECRET_TOKEN qui sotto e lo stesso token nell'app Tangerines.
 * 5. Clicca "Distribuisci" -> "Nuova distribuzione" -> Tipo: "App web".
 *    - Esegui come: "Me"
 *    - Chi ha accesso: "Chiunque" (necessario per le POST dall'app Android; la sicurezza e' garantita da SECRET_TOKEN)
 * 6. Copia l'URL della Web App (/exec) e incollalo nelle Impostazioni di Tangerines.
 */

const SHEET_NAME = 'TangerinesLog';
const WEIGHT_SHEET_NAME = 'Weight Tracking';
const SECRET_TOKEN = ''; // Opzionale: inserisci una stringa segreta e copiala nelle Impostazioni dell'app

const HEADERS = [
  'LogId',
  'Date',
  'Time',
  'Food',
  'Grams',
  'Kcal',
  'Protein',
  'Carbs',
  'Fat',
  'Source',
  'UpdatedAt'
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

    let upserted = 0;
    let deleted = 0;

    for (let i = 0; i < operations.length; i++) {
      const op = operations[i];
      const logId = String(op.log_id || '');
      if (!logId) continue;

      if (op.op === 'DELETE') {
        const rowNum = indexMap[logId];
        if (rowNum) {
          sheet.deleteRow(rowNum);
          // Ricostruisce mappa indici dopo cancellazione riga
          Object.keys(indexMap).forEach(function(k) {
            if (indexMap[k] > rowNum) indexMap[k] = indexMap[k] - 1;
          });
          delete indexMap[logId];
          deleted++;
        }
      } else {
        // UPSERT (aggiunge o aggiorna la riga corrispondente a log_id)
        const rowValues = [
          logId,
          op.date || '',
          op.time || '',
          op.name || '',
          Number(op.grams || 0),
          Number(op.kcal || 0),
          Number(op.protein || 0),
          Number(op.carbs || 0),
          Number(op.fat || 0),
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
    if (id) {
      map[id] = i + 2;
    }
  }
  return map;
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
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
