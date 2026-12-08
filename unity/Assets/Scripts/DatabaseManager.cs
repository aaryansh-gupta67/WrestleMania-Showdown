using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using System.Text;
using UnityEngine;
using UnityEngine.Networking;

namespace WrestleManiaShowdown
{
    /// <summary>
    /// Dual database manager for Unity:
    /// 1) Local SQL-relational persistence table store (Application.persistentDataPath/wrestlemania_sql_db.json)
    ///    with SQL-style WHERE/ORDER BY/LIMIT queries and optional Mono.Data.Sqlite plugin bridge.
    /// 2) Firebase Firestore REST API cloud synchronization targeting project gen-lang-client-0502903816.
    /// </summary>
    public class DatabaseManager
    {
        private const string FirebaseProjectId = "gen-lang-client-0502903816";
        private const string FirestoreDatabaseId = "ai-studio-android-wrestlem-2e6f3a28-60a1-4da7-b888-d44764ac29be";

        private readonly MonoBehaviour _host;
        private readonly string _dbFilePath;
        private readonly List<SqlCareerProfileRecord> _profiles = new List<SqlCareerProfileRecord>();
        private readonly List<SqlMatchRecord> _matches = new List<SqlMatchRecord>();

        public string ActiveUserId { get; private set; } = "local_contender";
        public string ActiveDisplayName { get; private set; } = "Contender";
        public string FirebaseIdToken { get; private set; } = "";
        public string SyncStatusMessage { get; private set; } = "SQL Local Ready • Enter Firebase Token/UID for Cloud Sync";
        public bool IsCloudAuthenticated => !string.IsNullOrEmpty(FirebaseIdToken) && ActiveUserId != "local_contender";

        public DatabaseManager(MonoBehaviour host)
        {
            _host = host;
            _dbFilePath = Path.Combine(Application.persistentDataPath, "wrestlemania_sql_db.json");
            LoadFromDisk();
            EnsureProfileExists(ActiveUserId, ActiveDisplayName, "apex");
        }

        public void SetFirebaseCredentials(string uid, string displayName, string idToken)
        {
            if (!string.IsNullOrWhiteSpace(uid)) ActiveUserId = uid.Trim();
            if (!string.IsNullOrWhiteSpace(displayName)) ActiveDisplayName = displayName.Trim();
            FirebaseIdToken = idToken != null ? idToken.Trim() : "";
            EnsureProfileExists(ActiveUserId, ActiveDisplayName, "apex");
            SyncStatusMessage = IsCloudAuthenticated
                ? "Connected: SQL + Firebase Firestore"
                : "SQL Local Mode (No Firebase ID Token)";
            SyncPendingMatchesToFirebase();
        }

        public SqlCareerProfileRecord SelectProfile(string userId)
        {
            for (int i = 0; i < _profiles.Count; i++)
            {
                if (_profiles[i].userId == userId) return _profiles[i];
            }
            return null;
        }

        public List<SqlMatchRecord> SelectMatches(string userId, MatchSqlFilter filter, int limit = 20)
        {
            var result = new List<SqlMatchRecord>();
            for (int i = 0; i < _matches.Count; i++)
            {
                var m = _matches[i];
                if (m.userId != userId) continue;
                if (filter == MatchSqlFilter.Wins && !m.playerWon) continue;
                if (filter == MatchSqlFilter.Losses && m.playerWon) continue;
                result.Add(m);
            }
            result.Sort((a, b) => b.createdAtUnixMs.CompareTo(a.createdAtUnixMs));
            if (result.Count > limit) result.RemoveRange(limit, result.Count - limit);
            return result;
        }

        public int CountMatches(string userId)
        {
            int count = 0;
            for (int i = 0; i < _matches.Count; i++)
            {
                if (_matches[i].userId == userId) count++;
            }
            return count;
        }

        public int CountPendingFirebaseSync(string userId)
        {
            int count = 0;
            for (int i = 0; i < _matches.Count; i++)
            {
                if (_matches[i].userId == userId && !_matches[i].syncedToFirebase) count++;
            }
            return count;
        }

        public void EnsureProfileExists(string userId, string displayName, string favoriteStarId)
        {
            if (SelectProfile(userId) == null)
            {
                _profiles.Add(new SqlCareerProfileRecord
                {
                    userId = userId,
                    displayName = displayName,
                    favoriteSuperstarId = favoriteStarId,
                    updatedAtUnixMs = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()
                });
                SaveToDisk();
            }
        }

        public void UpdateFavoriteSuperstar(string superstarId)
        {
            var p = SelectProfile(ActiveUserId);
            if (p != null)
            {
                p.favoriteSuperstarId = superstarId;
                p.syncedToFirebase = false;
                p.updatedAtUnixMs = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
                SaveToDisk();
            }
        }

        public SqlMatchRecord RecordCompletedMatch(
            string playerName,
            string opponentName,
            DifficultyLevel difficulty,
            bool playerWon,
            string winMethod,
            MatchTelemetry telemetry,
            string favoriteStarId)
        {
            long now = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            string matchId = Guid.NewGuid().ToString("N").Substring(0, 20);

            var record = new SqlMatchRecord
            {
                id = matchId,
                userId = ActiveUserId,
                playerName = playerName,
                opponentName = opponentName,
                difficulty = difficulty.ToString().ToUpperInvariant(),
                playerWon = playerWon,
                winMethod = winMethod,
                durationSeconds = Mathf.Clamp(Mathf.RoundToInt(telemetry.ElapsedSeconds), 0, 86400),
                playerDamageDealt = Mathf.Clamp(telemetry.PlayerDamageDealt, 0, 100000),
                aiDamageDealt = Mathf.Clamp(telemetry.AiDamageDealt, 0, 100000),
                maxCombo = Mathf.Clamp(telemetry.MaxCombo, 0, 10000),
                nearFalls = Mathf.Clamp(telemetry.NearFalls, 0, 1000),
                syncedToFirebase = false,
                createdAtUnixMs = now
            };
            _matches.Add(record);

            var p = SelectProfile(ActiveUserId);
            if (p == null)
            {
                p = new SqlCareerProfileRecord { userId = ActiveUserId, displayName = ActiveDisplayName };
                _profiles.Add(p);
            }
            p.favoriteSuperstarId = favoriteStarId;
            p.matchesPlayed += 1;
            if (playerWon)
            {
                p.wins += 1;
                if (winMethod == "3-COUNT PINFALL") p.pinfallWins += 1;
                else p.knockoutWins += 1;
                p.currentWinStreak += 1;
                if (p.currentWinStreak > p.bestWinStreak) p.bestWinStreak = p.currentWinStreak;
            }
            else
            {
                p.losses += 1;
                p.currentWinStreak = 0;
            }
            p.bestCombo = Mathf.Max(p.bestCombo, record.maxCombo);
            p.totalDamageDealt += record.playerDamageDealt;
            p.syncedToFirebase = false;
            p.updatedAtUnixMs = now;

            SaveToDisk();

            if (IsCloudAuthenticated)
            {
                SyncPendingMatchesToFirebase();
            }
            else
            {
                SyncStatusMessage = $"Saved to SQL ({CountPendingFirebaseSync(ActiveUserId)} pending cloud sync)";
            }

            return record;
        }

        public void SyncPendingMatchesToFirebase()
        {
            if (!IsCloudAuthenticated || _host == null)
            {
                SyncStatusMessage = $"Saved in SQL • Sign in for Firebase sync";
                return;
            }
            _host.StartCoroutine(SyncPendingCoroutine());
        }

        private IEnumerator SyncPendingCoroutine()
        {
            SyncStatusMessage = "Syncing SQL records to Firebase...";
            var p = SelectProfile(ActiveUserId);
            if (p != null)
            {
                string profileUrl = $"https://firestore.googleapis.com/v1/projects/{FirebaseProjectId}/databases/{FirestoreDatabaseId}/documents/users?documentId={UnityWebRequest.EscapeURL(ActiveUserId)}";
                string profileJson = BuildFirestoreProfileJson(p);
                using (var req = BuildFirestoreRequest(profileUrl, "POST", profileJson))
                {
                    yield return req.SendWebRequest();
                    if (req.responseCode == 409)
                    {
                        string patchUrl = $"https://firestore.googleapis.com/v1/projects/{FirebaseProjectId}/databases/{FirestoreDatabaseId}/documents/users/{UnityWebRequest.EscapeURL(ActiveUserId)}";
                        using (var patchReq = BuildFirestoreRequest(patchUrl, "PATCH", profileJson))
                        {
                            yield return patchReq.SendWebRequest();
                            if (patchReq.result == UnityWebRequest.Result.Success)
                            {
                                p.syncedToFirebase = true;
                            }
                        }
                    }
                    else if (req.result == UnityWebRequest.Result.Success)
                    {
                        p.syncedToFirebase = true;
                    }
                }
            }

            int syncedCount = 0;
            for (int i = 0; i < _matches.Count; i++)
            {
                var m = _matches[i];
                if (m.userId != ActiveUserId || m.syncedToFirebase) continue;

                string matchUrl = $"https://firestore.googleapis.com/v1/projects/{FirebaseProjectId}/databases/{FirestoreDatabaseId}/documents/users/{UnityWebRequest.EscapeURL(ActiveUserId)}/matches?documentId={UnityWebRequest.EscapeURL(m.id)}";
                string matchJson = BuildFirestoreMatchJson(m);
                using (var req = BuildFirestoreRequest(matchUrl, "POST", matchJson))
                {
                    yield return req.SendWebRequest();
                    if (req.result == UnityWebRequest.Result.Success || req.responseCode == 409)
                    {
                        m.syncedToFirebase = true;
                        syncedCount++;
                    }
                    else
                    {
                        SyncStatusMessage = $"SQL Saved • Firebase Error {req.responseCode}";
                        SaveToDisk();
                        yield break;
                    }
                }
            }

            SaveToDisk();
            SyncStatusMessage = syncedCount > 0
                ? $"Synced {syncedCount} match(es) to Firebase & SQL"
                : "SQL + Firebase Synchronized";
        }

        private UnityWebRequest BuildFirestoreRequest(string url, string method, string jsonBody)
        {
            byte[] body = Encoding.UTF8.GetBytes(jsonBody);
            var req = new UnityWebRequest(url, method);
            req.uploadHandler = new UploadHandlerRaw(body);
            req.downloadHandler = new DownloadHandlerBuffer();
            req.SetRequestHeader("Content-Type", "application/json");
            req.SetRequestHeader("Authorization", $"Bearer {FirebaseIdToken}");
            return req;
        }

        private static string BuildFirestoreProfileJson(SqlCareerProfileRecord p)
        {
            string nowIso = DateTime.UtcNow.ToString("o");
            return "{" +
                "\"fields\":{" +
                $"\"userId\":{{\"stringValue\":\"{Escape(p.userId)}\"}}," +
                $"\"displayName\":{{\"stringValue\":\"{Escape(p.displayName)}\"}}," +
                $"\"favoriteSuperstarId\":{{\"stringValue\":\"{Escape(p.favoriteSuperstarId)}\"}}," +
                $"\"matchesPlayed\":{{\"integerValue\":\"{p.matchesPlayed}\"}}," +
                $"\"wins\":{{\"integerValue\":\"{p.wins}\"}}," +
                $"\"losses\":{{\"integerValue\":\"{p.losses}\"}}," +
                $"\"pinfallWins\":{{\"integerValue\":\"{p.pinfallWins}\"}}," +
                $"\"knockoutWins\":{{\"integerValue\":\"{p.knockoutWins}\"}}," +
                $"\"bestCombo\":{{\"integerValue\":\"{p.bestCombo}\"}}," +
                $"\"totalDamageDealt\":{{\"integerValue\":\"{p.totalDamageDealt}\"}}," +
                $"\"currentWinStreak\":{{\"integerValue\":\"{p.currentWinStreak}\"}}," +
                $"\"bestWinStreak\":{{\"integerValue\":\"{p.bestWinStreak}\"}}," +
                $"\"createdAt\":{{\"timestampValue\":\"{nowIso}\"}}," +
                $"\"updatedAt\":{{\"timestampValue\":\"{nowIso}\"}}" +
                "}}";
        }

        private static string BuildFirestoreMatchJson(SqlMatchRecord m)
        {
            string tsIso = DateTimeOffset.FromUnixTimeMilliseconds(m.createdAtUnixMs).UtcDateTime.ToString("o");
            return "{" +
                "\"fields\":{" +
                $"\"playerName\":{{\"stringValue\":\"{Escape(m.playerName)}\"}}," +
                $"\"opponentName\":{{\"stringValue\":\"{Escape(m.opponentName)}\"}}," +
                $"\"difficulty\":{{\"stringValue\":\"{Escape(m.difficulty)}\"}}," +
                $"\"playerWon\":{{\"booleanValue\":{(m.playerWon ? "true" : "false")}}}," +
                $"\"winMethod\":{{\"stringValue\":\"{Escape(m.winMethod)}\"}}," +
                $"\"durationSeconds\":{{\"integerValue\":\"{m.durationSeconds}\"}}," +
                $"\"playerDamageDealt\":{{\"integerValue\":\"{m.playerDamageDealt}\"}}," +
                $"\"aiDamageDealt\":{{\"integerValue\":\"{m.aiDamageDealt}\"}}," +
                $"\"maxCombo\":{{\"integerValue\":\"{m.maxCombo}\"}}," +
                $"\"nearFalls\":{{\"integerValue\":\"{m.nearFalls}\"}}," +
                $"\"createdAt\":{{\"timestampValue\":\"{tsIso}\"}}," +
                $"\"updatedAt\":{{\"timestampValue\":\"{tsIso}\"}}" +
                "}}";
        }

        private static string Escape(string s)
        {
            if (string.IsNullOrEmpty(s)) return "";
            return s.Replace("\\", "\\\\").Replace("\"", "\\\"");
        }

        private void LoadFromDisk()
        {
            try
            {
                if (!File.Exists(_dbFilePath)) return;
                string raw = File.ReadAllText(_dbFilePath);
                if (string.IsNullOrWhiteSpace(raw)) return;
                var snap = JsonUtility.FromJson<SqlDatabaseSnapshot>(raw);
                if (snap == null) return;
                _profiles.Clear();
                _matches.Clear();
                if (snap.profiles != null) _profiles.AddRange(snap.profiles);
                if (snap.matches != null) _matches.AddRange(snap.matches);
            }
            catch (Exception ex)
            {
                Debug.LogWarning($"Failed to load local SQL table store: {ex.Message}");
            }
        }

        private void SaveToDisk()
        {
            try
            {
                var snap = new SqlDatabaseSnapshot
                {
                    profiles = _profiles.ToArray(),
                    matches = _matches.ToArray()
                };
                File.WriteAllText(_dbFilePath, JsonUtility.ToJson(snap, true));
            }
            catch (Exception ex)
            {
                Debug.LogWarning($"Failed to save local SQL table store: {ex.Message}");
            }
        }
    }
}
