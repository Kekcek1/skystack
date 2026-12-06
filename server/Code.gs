/**
 * SKYSTACK — anonymous global leaderboard.
 *
 * Setup:
 *  1. Create a Google Sheet.
 *  2. Extensions → Apps Script, paste this file.
 *  3. Change SECRET below to a long random string.
 *  4. Deploy → New deployment → Web app
 *       Execute as: Me
 *       Who has access: Anyone
 *     Copy the /exec URL.
 *  5. Put the URL and the same secret into
 *     app/res/values/leaderboard.xml.
 *
 * The endpoint stores only: random display name (SKY-123456), best score,
 * update time. No Google account, e-mail, phone, advertising ID or device ID.
 */

var SECRET = 'CHANGE_ME_TO_A_LONG_RANDOM_SECRET';
var SHEET_NAME = 'scores';
var MAX_SCORE = 100000;
var MAX_ROWS = 100;

function doGet(e) {
  var name = String((e && e.parameter && e.parameter.name) || '');
  var limit = Math.min(parseInt((e && e.parameter && e.parameter.limit) || '50', 10) || 50, MAX_ROWS);
  var lock = LockService.getScriptLock();
  try {
    lock.waitLock(10000);
  } catch (err) {
    return json({ok: false, error: 'busy'});
  }
  try {
    var rows = readRows();
    rows.sort(function (a, b) {
      if (b.score !== a.score) return b.score - a.score;
      return a.updated - b.updated;
    });
    var top = rows.slice(0, limit).map(function (r, i) {
      return {rank: i + 1, name: r.name, score: r.score};
    });
    var you = 0;
    if (name) {
      for (var i = 0; i < rows.length; i++) {
        if (rows[i].name === name) {
          you = i + 1;
          break;
        }
      }
    }
    return json({ok: true, top: top, total: rows.length, you: you});
  } finally {
    lock.releaseLock();
  }
}

function doPost(e) {
  var data;
  try {
    data = JSON.parse(e.postData.contents);
  } catch (err) {
    return json({ok: false, error: 'bad json'});
  }
  if (!data || String(data.secret) !== SECRET) {
    return json({ok: false, error: 'forbidden'});
  }

  var name = sanitizeName(data.name);
  var score = parseInt(data.score, 10);
  if (!name || !isFinite(score) || score < 0 || score > MAX_SCORE) {
    return json({ok: false, error: 'bad data'});
  }

  var cache = CacheService.getScriptCache();
  var rateKey = 'rate_' + name;
  if (cache.get(rateKey)) {
    return json({ok: false, error: 'rate limited'});
  }
  cache.put(rateKey, '1', 10);

  var lock = LockService.getScriptLock();
  try {
    lock.waitLock(10000);
  } catch (err) {
    return json({ok: false, error: 'busy'});
  }
  try {
    var sh = sheet();
    var values = sh.getDataRange().getValues();
    var now = new Date();
    for (var i = 1; i < values.length; i++) {
      if (String(values[i][0]) === name) {
        var best = parseInt(values[i][1], 10) || 0;
        if (score > best) {
          sh.getRange(i + 1, 1, 1, 3).setValues([[name, score, now]]);
          best = score;
        }
        return json({ok: true, best: best});
      }
    }
    sh.appendRow([name, score, now]);
    return json({ok: true, best: score});
  } finally {
    lock.releaseLock();
  }
}

function sheet() {
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  if (!ss) throw new Error('Script must be bound to a Google Sheet');
  var sh = ss.getSheetByName(SHEET_NAME);
  if (!sh) {
    sh = ss.insertSheet(SHEET_NAME);
  }
  if (sh.getLastRow() === 0) {
    sh.appendRow(['name', 'score', 'updated']);
    sh.setFrozenRows(1);
  }
  return sh;
}

function readRows() {
  var sh = sheet();
  var values = sh.getDataRange().getValues();
  var out = [];
  for (var i = 1; i < values.length; i++) {
    var name = sanitizeName(values[i][0]);
    var score = parseInt(values[i][1], 10);
    var updated = values[i][2];
    if (!name || !isFinite(score) || score < 0 || score > MAX_SCORE) continue;
    out.push({
      name: name,
      score: score,
      updated: updated instanceof Date ? updated.getTime() : 0
    });
  }
  return out;
}

function sanitizeName(value) {
  var s = String(value || '').replace(/[^A-Za-z0-9_-]/g, '').slice(0, 16);
  return /^SKY-\d{6}$/.test(s) ? s : '';
}

function json(obj) {
  return ContentService
      .createTextOutput(JSON.stringify(obj))
      .setMimeType(ContentService.MimeType.JSON);
}
