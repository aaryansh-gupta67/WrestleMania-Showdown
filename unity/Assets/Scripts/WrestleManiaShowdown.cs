using System.Collections.Generic;
using UnityEngine;

namespace WrestleManiaShowdown
{
    public class WrestleManiaGame : MonoBehaviour
    {
        private const float VirtualW = 1280f;
        private const float VirtualH = 720f;

        private const float MinX = -5.1f;
        private const float MaxX = 5.1f;
        private const float MinY = -2.6f;
        private const float MaxY = 1.75f;

        private Texture2D _whiteTex;
        private Texture2D _logoTex;
        private Texture2D _arenaTex;

        private RingArena2DView _arenaView;
        private WrestlerRig2D _playerRig;
        private WrestlerRig2D _cpuRig;
        private SoundSynth _sound;
        private DatabaseManager _db;

        private readonly List<ShockwaveEffect2D> _shockwaves = new List<ShockwaveEffect2D>();
        private readonly List<FloatingPopup2D> _popups = new List<FloatingPopup2D>();

        private bool _inMenu = true;
        private bool _isPaused = false;
        private bool _matchOver = false;
        private bool _playerWon = false;

        private int _selectedPlayerIdx = 0;
        private int _selectedOpponentIdx = 2;
        private DifficultyLevel _difficulty = DifficultyLevel.Contender;
        private MatchSqlFilter _sqlFilter = MatchSqlFilter.All;

        private bool _showCloudAuthPanel = false;
        private string _inputUid = "";
        private string _inputDisplayName = "Contender";
        private string _inputToken = "";

        private FighterState _p;
        private FighterState _cpu;
        private MatchTelemetry _telemetry;

        private bool _pinActive = false;
        private bool _pinnerIsPlayer = true;
        private float _pinElapsed = 0f;
        private float _escapeProgress = 0f;
        private float _kickoutThreshold = 1.0f;
        private int _lastPinCount = 0;

        private float _aiThinkTimer = 0.25f;
        private float _aiStrafeSign = 1f;
        private float _hitStopTimer = 0f;
        private float _cameraShake = 0f;
        private float _ropeFlexL, _ropeFlexR, _ropeFlexT, _ropeFlexB;

        private string _bannerText = "SHOWDOWN BEGINS!";
        private float _bannerTimer = 1.5f;

        private readonly Color _obsidian = new Color(5f / 255f, 12f / 255f, 20f / 255f, 1f);
        private readonly Color _slate = new Color(15f / 255f, 23f / 255f, 42f / 255f, 0.94f);
        private readonly Color _cyan = new Color(0f, 229f / 255f, 1f, 1f);
        private readonly Color _crimson = new Color(1f, 46f / 255f, 84f / 255f, 1f);
        private readonly Color _gold = new Color(1f, 184f / 255f, 0f, 1f);
        private readonly Color _emerald = new Color(0f, 230f / 255f, 118f / 255f, 1f);

        private Vector3 _camBasePos = new Vector3(0f, 0f, -10f);

        [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
        private static void Bootstrap()
        {
            if (FindObjectOfType<WrestleManiaGame>() != null) return;

            var cam = Camera.main;
            if (cam == null)
            {
                var camObj = new GameObject("Main Camera");
                cam = camObj.AddComponent<Camera>();
                cam.tag = "MainCamera";
            }
            cam.orthographic = true;
            cam.orthographicSize = 5.2f;
            cam.transform.position = new Vector3(0f, 0f, -10f);
            cam.clearFlags = CameraClearFlags.SolidColor;
            cam.backgroundColor = new Color(5f / 255f, 12f / 255f, 20f / 255f, 1f);

            var host = new GameObject("WrestleManiaDirector");
            DontDestroyOnLoad(host);
            host.AddComponent<WrestleManiaGame>();
        }

        private void Awake()
        {
            _whiteTex = new Texture2D(1, 1);
            _whiteTex.SetPixel(0, 0, Color.white);
            _whiteTex.Apply();

            _logoTex = Resources.Load<Texture2D>("logo");
            _arenaTex = Resources.Load<Texture2D>("arena_hero");

            var cam = Camera.main;
            if (cam != null)
            {
                cam.orthographic = true;
                cam.orthographicSize = 5.2f;
                cam.transform.position = _camBasePos;
                cam.clearFlags = CameraClearFlags.SolidColor;
                cam.backgroundColor = _obsidian;
            }

            _sound = new SoundSynth(gameObject);
            _db = new DatabaseManager(this);

            _arenaView = new RingArena2DView(_arenaTex);
            _playerRig = new WrestlerRig2D("PlayerRig2D", true);
            _cpuRig = new WrestlerRig2D("CpuRig2D", false);

            var profile = _db.SelectProfile(_db.ActiveUserId);
            if (profile != null)
            {
                for (int i = 0; i < SuperstarRoster.All.Length; i++)
                {
                    if (SuperstarRoster.All[i].Id == profile.favoriteSuperstarId)
                    {
                        _selectedPlayerIdx = i;
                        if (_selectedOpponentIdx == i) _selectedOpponentIdx = (i + 1) % SuperstarRoster.All.Length;
                        break;
                    }
                }
            }

            ResetMatchState();
            SetWorldVisible(false);
        }

        private void OnDestroy()
        {
            if (_whiteTex != null) Destroy(_whiteTex);
        }

        private void SetWorldVisible(bool visible)
        {
            _arenaView?.SetVisible(visible);
            _playerRig?.SetVisible(visible);
            _cpuRig?.SetVisible(visible);
        }

        private void StartMatch()
        {
            ClearTempEffects();
            ResetMatchState();
            _inMenu = false;
            _isPaused = false;
            SetWorldVisible(true);
            _sound.Play(SoundCue.Bell);
            TriggerBanner($"{_p.Profile.Name} VS {_cpu.Profile.Name}", 1.5f);
        }

        private void ReturnToMenu()
        {
            ClearTempEffects();
            _inMenu = true;
            _isPaused = false;
            SetWorldVisible(false);
            if (Camera.main != null) Camera.main.transform.position = _camBasePos;
        }

        private void ClearTempEffects()
        {
            for (int i = 0; i < _shockwaves.Count; i++)
            {
                if (_shockwaves[i].Transform != null) Destroy(_shockwaves[i].Transform.gameObject);
            }
            _shockwaves.Clear();

            for (int i = 0; i < _popups.Count; i++)
            {
                if (_popups[i].Transform != null) Destroy(_popups[i].Transform.gameObject);
            }
            _popups.Clear();
        }

        private void ResetMatchState()
        {
            var pStar = SuperstarRoster.All[_selectedPlayerIdx];
            var oStar = SuperstarRoster.All[_selectedOpponentIdx];

            _p = new FighterState
            {
                IsPlayer = true,
                Profile = pStar,
                X = -2.4f,
                Y = -0.4f,
                FacingRight = true,
                Hp = pStar.MaxHp,
                TrailingHp = pStar.MaxHp
            };
            _cpu = new FighterState
            {
                IsPlayer = false,
                Profile = oStar,
                X = 2.4f,
                Y = -0.4f,
                FacingRight = false,
                Hp = oStar.MaxHp,
                TrailingHp = oStar.MaxHp
            };
            _telemetry = new MatchTelemetry();
            _pinActive = false;
            _pinElapsed = 0f;
            _escapeProgress = 0f;
            _lastPinCount = 0;
            _matchOver = false;
            _cameraShake = 0f;
            _hitStopTimer = 0f;
            _ropeFlexL = _ropeFlexR = _ropeFlexT = _ropeFlexB = 0f;
        }

        private void TriggerBanner(string text, float duration = 1.3f)
        {
            _bannerText = text;
            _bannerTimer = duration;
        }

        private void Update()
        {
            float dt = Mathf.Min(Time.deltaTime, 0.05f);

            if (_inMenu)
            {
                if (Input.GetKeyDown(KeyCode.Return)) StartMatch();
                return;
            }

            if (Input.GetKeyDown(KeyCode.Escape) || Input.GetKeyDown(KeyCode.P))
            {
                if (_matchOver) ReturnToMenu();
                else _isPaused = !_isPaused;
                return;
            }

            if (_isPaused) return;

            StepVisualEffects(dt);

            if (_matchOver)
            {
                if (Input.GetKeyDown(KeyCode.R) || Input.GetKeyDown(KeyCode.Return)) StartMatch();
                SyncRigs();
                return;
            }

            if (_bannerTimer > 0f) _bannerTimer -= dt;

            if (_hitStopTimer > 0f)
            {
                _hitStopTimer = Mathf.Max(0f, _hitStopTimer - dt);
                SyncRigs();
                return;
            }

            _telemetry.ElapsedSeconds += dt;

            if (_pinActive)
            {
                StepPinSequence(dt);
                SyncRigs();
                return;
            }

            UpdatePlayerInput(dt);
            UpdateCpuAi(dt);
            StepFighterPhysics(_p, _cpu, dt);
            StepFighterPhysics(_cpu, _p, dt);
            ResolveCombatHits();

            SyncRigs();
        }

        private void StepVisualEffects(float dt)
        {
            _cameraShake = Mathf.Max(0f, _cameraShake - dt * 1.4f);
            if (Camera.main != null)
            {
                if (_cameraShake > 0.01f)
                {
                    float sx = Mathf.Sin(_telemetry.ElapsedSeconds * 95f) * _cameraShake;
                    float sy = Mathf.Cos(_telemetry.ElapsedSeconds * 115f) * _cameraShake * 0.65f;
                    Camera.main.transform.position = _camBasePos + new Vector3(sx, sy, 0f);
                }
                else
                {
                    Camera.main.transform.position = _camBasePos;
                }
            }

            _ropeFlexL = Mathf.Max(0f, _ropeFlexL - dt * 3.5f);
            _ropeFlexR = Mathf.Max(0f, _ropeFlexR - dt * 3.5f);
            _ropeFlexT = Mathf.Max(0f, _ropeFlexT - dt * 3.5f);
            _ropeFlexB = Mathf.Max(0f, _ropeFlexB - dt * 3.5f);

            for (int i = _shockwaves.Count - 1; i >= 0; i--)
            {
                _shockwaves[i].Step(dt);
                if (_shockwaves[i].IsDead)
                {
                    if (_shockwaves[i].Transform != null) Destroy(_shockwaves[i].Transform.gameObject);
                    _shockwaves.RemoveAt(i);
                }
            }

            for (int i = _popups.Count - 1; i >= 0; i--)
            {
                _popups[i].Step(dt);
                if (_popups[i].IsDead)
                {
                    if (_popups[i].Transform != null) Destroy(_popups[i].Transform.gameObject);
                    _popups.RemoveAt(i);
                }
            }
        }

        private void SyncRigs()
        {
            if (_arenaView != null)
            {
                bool canPin = !_pinActive && _cpu.IsKnockedDown && !_p.IsBusy && Vector2.Distance(new Vector2(_p.X, _p.Y), new Vector2(_cpu.X, _cpu.Y)) <= 1.55f;
                _arenaView.UpdateVisuals(_telemetry.ElapsedSeconds, _ropeFlexL, _ropeFlexR, _ropeFlexT, _ropeFlexB, canPin, new Vector2(_cpu.X, _cpu.Y));
            }

            if (_p.Y <= _cpu.Y)
            {
                _cpuRig?.Sync(_cpu, _telemetry.ElapsedSeconds, 12);
                _playerRig?.Sync(_p, _telemetry.ElapsedSeconds, 26);
            }
            else
            {
                _playerRig?.Sync(_p, _telemetry.ElapsedSeconds, 12);
                _cpuRig?.Sync(_cpu, _telemetry.ElapsedSeconds, 26);
            }
        }

        private void UpdatePlayerInput(float dt)
        {
            if (!_p.IsBusy)
            {
                float mx = (Input.GetKey(KeyCode.D) || Input.GetKey(KeyCode.RightArrow) ? 1f : 0f)
                         - (Input.GetKey(KeyCode.A) || Input.GetKey(KeyCode.LeftArrow) ? 1f : 0f);
                float my = (Input.GetKey(KeyCode.W) || Input.GetKey(KeyCode.UpArrow) ? 1f : 0f)
                         - (Input.GetKey(KeyCode.S) || Input.GetKey(KeyCode.DownArrow) ? 1f : 0f);

                Vector2 move = new Vector2(mx, my);
                if (move.sqrMagnitude > 1f) move.Normalize();

                _p.X = Mathf.Clamp(_p.X + move.x * _p.Profile.MoveSpeed * dt, MinX, MaxX);
                _p.Y = Mathf.Clamp(_p.Y + move.y * _p.Profile.MoveSpeed * 0.78f * dt, MinY, MaxY);
                bool moving = move.sqrMagnitude > 0.02f;
                _p.Action = moving ? FighterAction.Move : FighterAction.Idle;
                if (moving) _p.WalkPhase += dt * 11f;
                _p.FacingRight = Mathf.Abs(mx) > 0.1f ? mx > 0f : (_cpu.X >= _p.X);
            }

            if (Input.GetKeyDown(KeyCode.J)) ExecutePlayerCommand(0);
            else if (Input.GetKeyDown(KeyCode.K)) ExecutePlayerCommand(1);
            else if (Input.GetKeyDown(KeyCode.L)) ExecutePlayerCommand(2);
            else if (Input.GetKeyDown(KeyCode.Space)) ExecutePlayerCommand(3);
        }

        private void ExecutePlayerCommand(int cmd)
        {
            if (_matchOver || _isPaused) return;
            if (_pinActive && !_pinnerIsPlayer)
            {
                float hpFactor = 0.45f + _p.HpRatio * 1.35f;
                _escapeProgress += 0.16f * hpFactor;
                return;
            }
            if (_p.IsBusy || _pinActive) return;

            float dist = Vector2.Distance(new Vector2(_p.X, _p.Y), new Vector2(_cpu.X, _cpu.Y));
            if (cmd == 0) StartAttack(_p, _cpu, FighterAction.Punch, 0.24f);
            else if (cmd == 1) StartAttack(_p, _cpu, FighterAction.Kick, 0.34f);
            else if (cmd == 2)
            {
                if (_cpu.IsKnockedDown && dist <= 1.55f) InitiatePin(true);
                else StartAttack(_p, _cpu, FighterAction.GrappleSlam, 0.48f);
            }
            else if (cmd == 3 && _p.IsFinisherReady)
            {
                StartAttack(_p, _cpu, FighterAction.Finisher, 0.68f);
            }
        }

        private void UpdateCpuAi(float dt)
        {
            if (_cpu.IsBusy) return;

            float dx = _p.X - _cpu.X;
            float dy = _p.Y - _cpu.Y;
            float dist = Mathf.Max(0.01f, Mathf.Sqrt(dx * dx + dy * dy));
            _cpu.FacingRight = dx >= 0f;

            if (_p.IsKnockedDown && (_p.HpRatio <= 0.38f || _p.Hp <= 0f))
            {
                if (dist <= 1.25f)
                {
                    InitiatePin(false);
                }
                else
                {
                    _cpu.X = Mathf.Clamp(_cpu.X + (dx / dist) * _cpu.Profile.MoveSpeed * dt, MinX, MaxX);
                    _cpu.Y = Mathf.Clamp(_cpu.Y + (dy / dist) * _cpu.Profile.MoveSpeed * 0.78f * dt, MinY, MaxY);
                    _cpu.Action = FighterAction.Move;
                    _cpu.WalkPhase += dt * 11f;
                }
                return;
            }

            float reaction = _difficulty == DifficultyLevel.Rookie ? 0.42f : (_difficulty == DifficultyLevel.Contender ? 0.24f : 0.14f);
            float aggression = _difficulty == DifficultyLevel.Rookie ? 0.55f : (_difficulty == DifficultyLevel.Contender ? 0.78f : 0.94f);

            _aiThinkTimer -= dt;
            if (_aiThinkTimer <= 0f)
            {
                _aiThinkTimer = reaction + Random.Range(0f, 0.14f);
                if (Random.value < 0.28f) _aiStrafeSign = -_aiStrafeSign;

                if (_cpu.IsFinisherReady && Mathf.Abs(dx) < 2.1f && Mathf.Abs(dy) < 0.75f)
                {
                    StartAttack(_cpu, _p, FighterAction.Finisher, 0.68f);
                    return;
                }
                if (Mathf.Abs(dx) <= 1.35f && Mathf.Abs(dy) <= 0.60f && Random.value < aggression)
                {
                    float r = Random.value;
                    if (r < 0.45f) StartAttack(_cpu, _p, FighterAction.Punch, 0.24f);
                    else if (r < 0.78f) StartAttack(_cpu, _p, FighterAction.Kick, 0.34f);
                    else StartAttack(_cpu, _p, FighterAction.GrappleSlam, 0.48f);
                    return;
                }
            }

            float pocketX = _p.X + (_cpu.X >= _p.X ? 1.05f : -1.05f);
            float pocketY = _p.Y + _aiStrafeSign * 0.18f;
            Vector2 toPocket = new Vector2(pocketX - _cpu.X, pocketY - _cpu.Y);
            if (toPocket.magnitude > 0.22f)
            {
                toPocket.Normalize();
                _cpu.X = Mathf.Clamp(_cpu.X + toPocket.x * _cpu.Profile.MoveSpeed * 0.88f * dt, MinX, MaxX);
                _cpu.Y = Mathf.Clamp(_cpu.Y + toPocket.y * _cpu.Profile.MoveSpeed * 0.72f * dt, MinY, MaxY);
                _cpu.Action = FighterAction.Move;
                _cpu.WalkPhase += dt * 10f;
            }
            else
            {
                _cpu.Action = FighterAction.Idle;
            }
        }

        private void StartAttack(FighterState a, FighterState d, FighterAction action, float duration)
        {
            a.FacingRight = d.X >= a.X;
            a.Action = action;
            a.ActionTimer = 0f;
            a.ActionDuration = duration;
            a.HitApplied = false;

            if (action == FighterAction.Punch)
            {
                a.ComboStep = a.ComboResetTimer > 0f ? (a.ComboStep + 1) % 3 : 0;
                a.ComboResetTimer = 0.7f;
                a.Vx = (a.FacingRight ? 1f : -1f) * 0.85f;
            }
            else if (action == FighterAction.Kick)
            {
                a.ComboStep = 0;
                a.ComboResetTimer = 0f;
                a.Vx = (a.FacingRight ? 1f : -1f) * 1.25f;
            }
            else if (action == FighterAction.Finisher)
            {
                Vector2 delta = new Vector2(d.X - a.X, d.Y - a.Y);
                float dist = Mathf.Max(0.1f, delta.magnitude);
                float speed = Mathf.Min(dist * 2.4f, 6.2f);
                a.Momentum = 0f;
                a.Vx = (delta.x / dist) * speed;
                a.Vy = (delta.y / dist) * speed * 0.75f;
                a.Vz = 3.2f;
                _cameraShake = 0.22f;
                _sound.Play(SoundCue.Finisher);
                TriggerBanner($"{a.Profile.FinisherName}!", 1.25f);
            }
        }

        private void StepFighterPhysics(FighterState f, FighterState other, float dt)
        {
            if (f.TrailingHp > f.Hp) f.TrailingHp = Mathf.Max(f.Hp, f.TrailingHp - 42f * dt);
            else f.TrailingHp = f.Hp;

            f.HitFlashTimer = Mathf.Max(0f, f.HitFlashTimer - dt);
            f.ComboResetTimer = Mathf.Max(0f, f.ComboResetTimer - dt);

            f.X += f.Vx * dt;
            f.Y += f.Vy * dt;
            f.Z += f.Vz * dt;

            float damp = 1f - Mathf.Min(1f, dt * 6.5f);
            f.Vx *= damp;
            f.Vy *= damp;
            f.Vz = (f.Z > 0f || f.Vz > 0f) ? f.Vz - 11.5f * dt : 0f;

            if (f.Z <= 0f)
            {
                f.Z = 0f;
                f.Vz = f.Vz < -2.6f ? -f.Vz * 0.22f : 0f;
            }

            if (f.X <= MinX)
            {
                f.X = MinX;
                if (Mathf.Abs(f.Vx) > 1.4f) { f.Vx = -f.Vx * 0.55f; _ropeFlexL = Mathf.Clamp(Mathf.Abs(f.Vx) / 3f, 0.25f, 1f); }
                else f.Vx = 0f;
            }
            else if (f.X >= MaxX)
            {
                f.X = MaxX;
                if (Mathf.Abs(f.Vx) > 1.4f) { f.Vx = -f.Vx * 0.55f; _ropeFlexR = Mathf.Clamp(Mathf.Abs(f.Vx) / 3f, 0.25f, 1f); }
                else f.Vx = 0f;
            }

            if (f.Y <= MinY)
            {
                f.Y = MinY;
                if (Mathf.Abs(f.Vy) > 1.0f) { f.Vy = -f.Vy * 0.5f; _ropeFlexB = 0.6f; }
                else f.Vy = 0f;
            }
            else if (f.Y >= MaxY)
            {
                f.Y = MaxY;
                if (Mathf.Abs(f.Vy) > 1.0f) { f.Vy = -f.Vy * 0.5f; _ropeFlexT = 0.6f; }
                else f.Vy = 0f;
            }

            f.ActionTimer += dt;
            if (f.Action == FighterAction.KnockedDown)
            {
                f.KnockdownTimer -= dt;
                if (f.KnockdownTimer <= 0f)
                {
                    f.Action = FighterAction.Idle;
                    f.ActionTimer = 0f;
                    if (f.Hp <= 0f) f.Hp = Mathf.Max(8f, f.Profile.MaxHp * 0.08f);
                }
            }
            else if (f.Action == FighterAction.Punch || f.Action == FighterAction.Kick ||
                     f.Action == FighterAction.GrappleSlam || f.Action == FighterAction.Finisher ||
                     f.Action == FighterAction.HitStun || f.Action == FighterAction.KickoutBurst)
            {
                if (f.ActionTimer >= f.ActionDuration)
                {
                    f.Action = FighterAction.Idle;
                    f.ActionTimer = 0f;
                }
            }
        }

        private void ResolveCombatHits()
        {
            TryResolveHit(_p, _cpu);
            TryResolveHit(_cpu, _p);
        }

        private void TryResolveHit(FighterState a, FighterState d)
        {
            if (a.HitApplied) return;
            float t = a.ActionTimer;
            bool inWindow = a.Action switch
            {
                FighterAction.Punch => t >= 0.06f && t <= 0.16f,
                FighterAction.Kick => t >= 0.10f && t <= 0.24f,
                FighterAction.GrappleSlam => t >= 0.24f && t <= 0.38f,
                FighterAction.Finisher => t >= 0.34f && t <= 0.52f,
                _ => false
            };
            if (!inWindow) return;
            if (d.Action == FighterAction.KnockedDown || d.Action == FighterAction.Pinned || d.Action == FighterAction.Pinning) return;

            float dx = d.X - a.X;
            float dy = Mathf.Abs(d.Y - a.Y);
            bool facing = a.Action == FighterAction.Finisher || (a.FacingRight && dx >= -0.32f) || (!a.FacingRight && dx <= 0.32f);
            float rangeX = a.Action == FighterAction.Finisher ? 2.1f : (a.Action == FighterAction.Kick ? 1.72f : 1.48f);
            if (!facing || Mathf.Abs(dx) > rangeX || dy > 0.85f) return;

            a.HitApplied = true;

            float diffMult = a.IsPlayer ? 1f : (_difficulty == DifficultyLevel.Rookie ? 0.85f : (_difficulty == DifficultyLevel.Contender ? 1f : 1.15f));
            float rawDmg = a.Action switch
            {
                FighterAction.Punch => (7.5f + a.ComboStep * 3f) * a.Profile.StrikePower,
                FighterAction.Kick => 13.5f * a.Profile.StrikePower,
                FighterAction.GrappleSlam => 19.5f * a.Profile.GrapplePower,
                FighterAction.Finisher => 35f * (a.Profile.StrikePower + a.Profile.GrapplePower) * 0.5f,
                _ => 0f
            } * diffMult;

            d.Hp = Mathf.Max(0f, d.Hp - rawDmg);
            float dRatio = d.HpRatio;
            bool wasArmed = a.IsFinisherReady;
            if (a.Action != FighterAction.Finisher)
            {
                float gain = a.Action == FighterAction.GrappleSlam ? 22f : (a.Action == FighterAction.Kick ? 15f : 11f);
                a.Momentum = Mathf.Clamp(a.Momentum + gain, 0f, 100f);
            }

            bool knockdown = a.Action == FighterAction.Finisher ||
                             a.Action == FighterAction.GrappleSlam ||
                             (a.Action == FighterAction.Kick && (dRatio <= 0.58f || d.Hp <= 0f)) ||
                             (a.Action == FighterAction.Punch && ((a.ComboStep == 2 && dRatio <= 0.65f) || d.Hp <= 0f));

            float knockDur = d.Hp <= 0f ? 5.6f : (a.Action == FighterAction.Finisher ? 4.6f : Mathf.Clamp(2.1f + (1f - dRatio) * 2.2f, 2.1f, 4.4f));
            float pushDir = d.X >= a.X ? 1f : -1f;

            d.Action = knockdown ? FighterAction.KnockedDown : FighterAction.HitStun;
            d.ActionTimer = 0f;
            d.ActionDuration = knockdown ? knockDur : 0.22f;
            d.KnockdownTimer = knockdown ? knockDur : 0f;
            d.HitFlashTimer = 0.16f;
            d.Vx = pushDir * (a.Action == FighterAction.Finisher ? 4.2f : (a.Action == FighterAction.Kick ? 3.8f : 2.1f));
            d.Vz = a.Action == FighterAction.Finisher ? 3.8f : (a.Action == FighterAction.GrappleSlam ? 2.9f : (knockdown ? 1.8f : 0f));
            d.Momentum = Mathf.Clamp(d.Momentum + 6f, 0f, 100f);

            bool heavy = a.Action == FighterAction.GrappleSlam || a.Action == FighterAction.Finisher || knockdown;
            _cameraShake = Mathf.Max(_cameraShake, a.Action == FighterAction.Finisher ? 0.28f : (heavy ? 0.15f : 0.06f));
            if (a.Action == FighterAction.Finisher) _hitStopTimer = 0.08f;
            else if (a.Action == FighterAction.GrappleSlam) _hitStopTimer = 0.045f;

            _sound.Play(a.Action == FighterAction.Punch ? SoundCue.Punch : (a.Action == FighterAction.Kick ? SoundCue.Kick : SoundCue.Slam));

            Color col = a.Action == FighterAction.Finisher ? _gold : (a.IsPlayer ? _cyan : _crimson);
            string label = a.Action == FighterAction.Finisher ? $"FINISHER! -{Mathf.RoundToInt(rawDmg)}" :
                           (a.Action == FighterAction.GrappleSlam ? $"SLAM! -{Mathf.RoundToInt(rawDmg)}" : $"-{Mathf.RoundToInt(rawDmg)}");
            _shockwaves.Add(new ShockwaveEffect2D(new Vector2((a.X + d.X) * 0.5f, d.Y + 0.4f), col, a.Action == FighterAction.Finisher ? 2.6f : (heavy ? 1.7f : 1.0f)));
            _popups.Add(new FloatingPopup2D(new Vector2(d.X, d.Y + 1.7f + d.Z), label, col, heavy ? 34 : 26));

            if (a.IsPlayer)
            {
                if (a.Action == FighterAction.Punch || a.Action == FighterAction.Kick) _telemetry.StrikesLanded++;
                else _telemetry.GrapplesLanded++;
                _telemetry.CurrentCombo++;
                if (_telemetry.CurrentCombo > _telemetry.MaxCombo) _telemetry.MaxCombo = _telemetry.CurrentCombo;
                _telemetry.PlayerDamageDealt += Mathf.RoundToInt(rawDmg);

                if (!wasArmed && a.IsFinisherReady) TriggerBanner($"FINISHER ARMED: {a.Profile.FinisherName}", 1.4f);
                else if (knockdown && dRatio <= 0.35f) TriggerBanner("KNOCKDOWN! PRESS [L] TO PIN!", 1.5f);
            }
            else
            {
                _telemetry.CurrentCombo = 0;
                _telemetry.AiDamageDealt += Mathf.RoundToInt(rawDmg);
            }
        }

        private void InitiatePin(bool pinnerIsPlayer)
        {
            FighterState pinner = pinnerIsPlayer ? _p : _cpu;
            FighterState pinned = pinnerIsPlayer ? _cpu : _p;

            float hpRatio = pinned.HpRatio;
            _kickoutThreshold = hpRatio <= 0.05f ? 3.8f : (hpRatio <= 0.22f ? 1.55f : (hpRatio <= 0.38f ? 1.05f : 0.65f));

            pinner.X = pinned.X + (pinned.FacingRight ? -0.22f : 0.22f);
            pinner.Y = pinned.Y + 0.05f;
            pinner.Z = 0f; pinner.Vx = 0f; pinner.Vy = 0f; pinner.Vz = 0f;
            pinner.FacingRight = pinned.X >= pinner.X;
            pinner.Action = FighterAction.Pinning;

            pinned.Vx = 0f; pinned.Vy = 0f; pinned.Vz = 0f; pinned.Z = 0f;
            pinned.Action = FighterAction.Pinned;

            _pinActive = true;
            _pinnerIsPlayer = pinnerIsPlayer;
            _pinElapsed = 0f;
            _escapeProgress = 0f;
            _lastPinCount = 0;
            TriggerBanner(pinnerIsPlayer ? "PIN ATTEMPT!" : "PINNED! MASH [J/K/L/SPACE]!", 1.0f);
        }

        private void StepPinSequence(float dt)
        {
            _pinElapsed += dt;
            if (!_pinnerIsPlayer && (Input.GetKeyDown(KeyCode.J) || Input.GetKeyDown(KeyCode.K) || Input.GetKeyDown(KeyCode.L) || Input.GetKeyDown(KeyCode.Space)))
            {
                _escapeProgress += 0.16f * (0.45f + _p.HpRatio * 1.35f);
            }

            int count = _pinElapsed >= 2.85f ? 3 : (_pinElapsed >= 1.80f ? 2 : (_pinElapsed >= 0.85f ? 1 : 0));
            if (count > _lastPinCount && count < 3)
            {
                _lastPinCount = count;
                _sound.Play(SoundCue.PinCount);
                TriggerBanner(count == 2 ? "2! SO CLOSE!" : "1!", 0.85f);
            }

            if (_pinnerIsPlayer)
            {
                float kickPower = _difficulty == DifficultyLevel.Rookie ? 0.55f : (_difficulty == DifficultyLevel.Contender ? 0.85f : 1.15f);
                float aiHp = _cpu.HpRatio;
                float autoRate = aiHp <= 0.06f ? 0.06f : (aiHp <= 0.22f ? 0.34f * kickPower : (aiHp <= 0.36f ? 0.62f * kickPower : 1.15f * kickPower));
                _escapeProgress += autoRate * dt;
            }

            if (count < 3 && _escapeProgress >= _kickoutThreshold)
            {
                _pinActive = false;
                if (count >= 2) _telemetry.NearFalls++;
                _sound.Play(SoundCue.Kickout);

                FighterState pinner = _pinnerIsPlayer ? _p : _cpu;
                FighterState escaped = _pinnerIsPlayer ? _cpu : _p;
                float pushDir = pinner.X >= escaped.X ? 1f : -1f;

                pinner.Action = FighterAction.KickoutBurst; pinner.ActionTimer = 0f; pinner.ActionDuration = 0.35f; pinner.Vx = pushDir * 4.2f; pinner.Vz = 1.6f;
                escaped.Action = FighterAction.KickoutBurst; escaped.ActionTimer = 0f; escaped.ActionDuration = 0.35f;
                escaped.Momentum = Mathf.Clamp(escaped.Momentum + 16f, 0f, 100f);
                escaped.Hp = Mathf.Max(escaped.Hp, escaped.Profile.MaxHp * 0.08f);

                _shockwaves.Add(new ShockwaveEffect2D(new Vector2(escaped.X, escaped.Y), _emerald, 2.5f));
                _cameraShake = 0.16f;
                TriggerBanner(count >= 2 ? "2.9! KICK OUT!" : "KICK OUT!", 1.3f);
            }
            else if (count >= 3)
            {
                _pinActive = false;
                _matchOver = true;
                _playerWon = _pinnerIsPlayer;
                _sound.Play(SoundCue.Victory);
                (_playerWon ? _p : _cpu).Action = FighterAction.Victory;
                (_playerWon ? _cpu : _p).Action = FighterAction.Defeated;
                _cameraShake = 0.22f;
                TriggerBanner(_playerWon ? "3! NEW CHAMPION!" : "3! DEFEAT!", 3.0f);

                _db.RecordCompletedMatch(
                    _p.Profile.Name,
                    _cpu.Profile.Name,
                    _difficulty,
                    _playerWon,
                    "3-COUNT PINFALL",
                    _telemetry,
                    _p.Profile.Id
                );
            }
        }

        private void OnGUI()
        {
            Matrix4x4 prev = GUI.matrix;
            GUI.matrix = Matrix4x4.TRS(Vector3.zero, Quaternion.identity, new Vector3(Screen.width / VirtualW, Screen.height / VirtualH, 1f));

            if (_inMenu) DrawMenuGui();
            else DrawMatchHudGui();

            GUI.matrix = prev;
        }

        private void DrawMenuGui()
        {
            DrawRect(new Rect(0, 0, VirtualW, VirtualH), _obsidian);
            if (_arenaTex != null)
            {
                Color prev = GUI.color;
                GUI.color = new Color(1f, 1f, 1f, 0.26f);
                GUI.DrawTexture(new Rect(0, 0, VirtualW, VirtualH), _arenaTex, ScaleMode.ScaleAndCrop);
                GUI.color = prev;
                DrawRect(new Rect(0, 0, VirtualW, VirtualH), new Color(_obsidian.r, _obsidian.g, _obsidian.b, 0.72f));
            }

            // Header bar
            if (_logoTex != null) GUI.DrawTexture(new Rect(36, 22, 68, 68), _logoTex, ScaleMode.ScaleToFit);
            DrawLeftText(new Rect(118, 22, 620, 38), "WRESTLEMANIA SHOWDOWN", 30, _gold, FontStyle.Bold);
            DrawLeftText(new Rect(118, 58, 620, 24), "UNITY 2D SPRITE ENGINE  //  SQL + FIREBASE CAREER LEDGER", 13, _cyan, FontStyle.Bold);

            // Firebase Auth / Cloud Sync Button top-right
            if (DrawAccentButton(new Rect(VirtualW - 310, 28, 274, 42), _showCloudAuthPanel ? "CLOSE CLOUD SYNC" : $"DB: {(_db.IsCloudAuthenticated ? "SQL + FIREBASE" : "LOCAL SQL MODE")}", _db.IsCloudAuthenticated ? _emerald : _cyan))
            {
                _showCloudAuthPanel = !_showCloudAuthPanel;
            }

            if (_showCloudAuthPanel)
            {
                DrawCloudCredentialsDrawer();
                return;
            }

            // Left Column: Player & Opponent Roster + Difficulty
            DrawPanel(new Rect(36, 108, 740, 245), _slate, _cyan);
            DrawLeftText(new Rect(54, 118, 300, 22), "SELECT YOUR SUPERSTAR", 13, _cyan, FontStyle.Bold);
            for (int i = 0; i < SuperstarRoster.All.Length; i++)
            {
                var star = SuperstarRoster.All[i];
                Rect card = new Rect(54 + i * 176, 146, 166, 190);
                bool sel = i == _selectedPlayerIdx;
                DrawPanel(card, sel ? new Color(0.10f, 0.17f, 0.28f, 0.96f) : new Color(0.06f, 0.10f, 0.16f, 0.92f), sel ? _cyan : new Color(0.25f, 0.35f, 0.48f, 0.6f));
                DrawLeftText(new Rect(card.x + 10, card.y + 8, card.width - 20, 20), star.StyleTag, 10, star.PrimaryColor, FontStyle.Bold);
                DrawLeftText(new Rect(card.x + 10, card.y + 30, card.width - 20, 24), star.Name, 13, Color.white, FontStyle.Bold);
                DrawLeftText(new Rect(card.x + 10, card.y + 54, card.width - 20, 18), $"PWR {star.PowerStat}  SPD {star.SpeedStat}  TEC {star.TechStat}", 11, new Color(0.75f, 0.82f, 0.92f, 1f), FontStyle.Normal);
                DrawLeftText(new Rect(card.x + 10, card.y + 78, card.width - 20, 34), star.FinisherName, 11, _gold, FontStyle.Bold);
                if (DrawAccentButton(new Rect(card.x + 10, card.y + 144, card.width - 20, 32), sel ? "SELECTED" : "CHOOSE P1", sel ? _cyan : new Color(0.35f, 0.45f, 0.6f, 1f)))
                {
                    _selectedPlayerIdx = i;
                    _db.UpdateFavoriteSuperstar(star.Id);
                }
            }

            // Opponent & Difficulty Bar
            DrawPanel(new Rect(36, 368, 740, 180), _slate, _crimson);
            DrawLeftText(new Rect(54, 378, 300, 22), "TARGET CPU RIVAL", 13, _crimson, FontStyle.Bold);
            for (int i = 0; i < SuperstarRoster.All.Length; i++)
            {
                var star = SuperstarRoster.All[i];
                bool sel = i == _selectedOpponentIdx;
                if (DrawAccentButton(new Rect(54 + i * 176, 408, 166, 38), star.Name, sel ? _crimson : new Color(0.28f, 0.34f, 0.45f, 1f)))
                {
                    _selectedOpponentIdx = i;
                }
            }

            DrawLeftText(new Rect(54, 462, 300, 22), "AI THREAT LEVEL", 13, _gold, FontStyle.Bold);
            DifficultyLevel[] diffs = { DifficultyLevel.Rookie, DifficultyLevel.Contender, DifficultyLevel.Legend };
            for (int i = 0; i < diffs.Length; i++)
            {
                bool sel = diffs[i] == _difficulty;
                if (DrawAccentButton(new Rect(54 + i * 234, 492, 222, 38), diffs[i].ToString().ToUpperInvariant(), sel ? _gold : new Color(0.28f, 0.34f, 0.45f, 1f)))
                {
                    _difficulty = diffs[i];
                }
            }

            // Controls strip + Enter Ring CTA
            DrawPanel(new Rect(36, 562, 740, 56), _slate, new Color(0.25f, 0.35f, 0.48f, 0.8f));
            DrawCenteredText(new Rect(36, 562, 740, 56), "MOVE: WASD / ARROWS   |   PUNCH: J   |   KICK: K   |   GRAPPLE / PIN: L   |   FINISHER: SPACE", 13, Color.white, FontStyle.Bold);

            if (DrawSolidButton(new Rect(36, 632, 740, 58), "ENTER THE RING [ENTER]", _gold, _obsidian, 20))
            {
                StartMatch();
            }

            // Right Column: SQL + Firebase Career Ledger
            DrawCareerLedgerPanel(new Rect(796, 108, 448, 582));
        }

        private void DrawCareerLedgerPanel(Rect r)
        {
            DrawPanel(r, _slate, _gold);
            DrawLeftText(new Rect(r.x + 16, r.y + 12, r.width - 32, 24), "SQL + FIREBASE CAREER LEDGER", 14, _gold, FontStyle.Bold);
            DrawLeftText(new Rect(r.x + 16, r.y + 36, r.width - 32, 20), _db.SyncStatusMessage, 11, _db.IsCloudAuthenticated ? _emerald : _cyan, FontStyle.Normal);

            var profile = _db.SelectProfile(_db.ActiveUserId);
            int played = profile != null ? profile.matchesPlayed : 0;
            int wins = profile != null ? profile.wins : 0;
            int losses = profile != null ? profile.losses : 0;
            int bestCombo = profile != null ? profile.bestCombo : 0;
            int streak = profile != null ? profile.currentWinStreak : 0;
            int pending = _db.CountPendingFirebaseSync(_db.ActiveUserId);

            DrawMetricBox(new Rect(r.x + 16, r.y + 66, 132, 54), "MATCHES", $"{played}", Color.white);
            DrawMetricBox(new Rect(r.x + 158, r.y + 66, 132, 54), "W - L", $"{wins} - {losses}", _emerald);
            DrawMetricBox(new Rect(r.x + 300, r.y + 66, 132, 54), "BEST COMBO", $"{bestCombo}X", _cyan);

            DrawLeftText(new Rect(r.x + 16, r.y + 132, 260, 20), $"SQL RECORDS: {_db.CountMatches(_db.ActiveUserId)}  |  STREAK: {streak}  |  PENDING: {pending}", 11, new Color(0.75f, 0.82f, 0.92f, 1f), FontStyle.Bold);

            if (pending > 0 && DrawAccentButton(new Rect(r.x + 320, r.y + 128, 112, 26), "SYNC CLOUD", _gold))
            {
                _db.SyncPendingMatchesToFirebase();
            }

            // SQL Filter Tabs (ALL / WINS / LOSSES)
            MatchSqlFilter[] filters = { MatchSqlFilter.All, MatchSqlFilter.Wins, MatchSqlFilter.Losses };
            string[] filterLabels = { "ALL (SQL)", "WINS", "LOSSES" };
            for (int i = 0; i < filters.Length; i++)
            {
                bool sel = _sqlFilter == filters[i];
                if (DrawAccentButton(new Rect(r.x + 16 + i * 140, r.y + 162, 132, 30), filterLabels[i], sel ? _cyan : new Color(0.30f, 0.38f, 0.50f, 1f)))
                {
                    _sqlFilter = filters[i];
                }
            }

            var rows = _db.SelectMatches(_db.ActiveUserId, _sqlFilter, 6);
            if (rows.Count == 0)
            {
                DrawCenteredText(new Rect(r.x + 16, r.y + 240, r.width - 32, 60), "No bouts logged in local SQL database yet.", 13, new Color(0.65f, 0.72f, 0.82f, 1f), FontStyle.Normal);
            }
            else
            {
                for (int i = 0; i < rows.Count; i++)
                {
                    var m = rows[i];
                    Rect rowRect = new Rect(r.x + 16, r.y + 206 + i * 58, r.width - 32, 50);
                    Color rowCol = m.playerWon ? _emerald : _crimson;
                    DrawPanel(rowRect, new Color(0.05f, 0.08f, 0.14f, 0.94f), rowCol);
                    string badge = m.playerWon ? "WIN" : "LOSS";
                    string syncTag = m.syncedToFirebase ? "CLOUD" : "SQL";
                    DrawLeftText(new Rect(rowRect.x + 10, rowRect.y + 4, rowRect.width - 80, 20), $"[{badge}] {m.playerName} vs {m.opponentName}", 12, rowCol, FontStyle.Bold);
                    DrawLeftText(new Rect(rowRect.x + rowRect.width - 66, rowRect.y + 4, 58, 20), syncTag, 10, m.syncedToFirebase ? _emerald : _gold, FontStyle.Bold);
                    DrawLeftText(new Rect(rowRect.x + 10, rowRect.y + 25, rowRect.width - 20, 18), $"{m.winMethod} • {m.difficulty} • {m.playerDamageDealt} DMG • {m.maxCombo}x", 11, new Color(0.75f, 0.82f, 0.92f, 1f), FontStyle.Normal);
                }
            }
        }

        private void DrawCloudCredentialsDrawer()
        {
            Rect box = new Rect(260, 140, 760, 400);
            DrawPanel(box, _slate, _cyan);
            DrawCenteredText(new Rect(box.x, box.y + 18, box.width, 30), "FIREBASE FIRESTORE CLOUD SYNC CONFIG", 20, _cyan, FontStyle.Bold);
            DrawCenteredText(new Rect(box.x + 30, box.y + 52, box.width - 60, 42), "All matches always save immediately to your local SQL database. Optionally enter your Firebase User UID and ID Token to mirror records to Firestore.", 13, new Color(0.80f, 0.86f, 0.94f, 1f), FontStyle.Normal);

            DrawLeftText(new Rect(box.x + 40, box.y + 110, 220, 24), "DISPLAY NAME", 12, _gold, FontStyle.Bold);
            _inputDisplayName = GUI.TextField(new Rect(box.x + 40, box.y + 136, 320, 32), _inputDisplayName);

            DrawLeftText(new Rect(box.x + 390, box.y + 110, 220, 24), "FIREBASE UID", 12, _gold, FontStyle.Bold);
            _inputUid = GUI.TextField(new Rect(box.x + 390, box.y + 136, 330, 32), _inputUid);

            DrawLeftText(new Rect(box.x + 40, box.y + 188, 300, 24), "FIREBASE AUTH ID TOKEN", 12, _gold, FontStyle.Bold);
            _inputToken = GUI.TextField(new Rect(box.x + 40, box.y + 214, 680, 34), _inputToken);

            DrawLeftText(new Rect(box.x + 40, box.y + 266, 680, 24), $"STATUS: {_db.SyncStatusMessage}", 12, _emerald, FontStyle.Bold);

            if (DrawSolidButton(new Rect(box.x + 40, box.y + 320, 320, 46), "SAVE & SYNC TO FIREBASE", _emerald, _obsidian, 15))
            {
                _db.SetFirebaseCredentials(_inputUid, _inputDisplayName, _inputToken);
                _showCloudAuthPanel = false;
            }
            if (DrawAccentButton(new Rect(box.x + 400, box.y + 320, 320, 46), "CANCEL", _crimson))
            {
                _showCloudAuthPanel = false;
            }
        }

        private void DrawMatchHudGui()
        {
            // Top Telemetry Header
            DrawPanel(new Rect(28, 14, VirtualW - 56, 38), _slate, new Color(0.25f, 0.35f, 0.48f, 0.8f));
            DrawLeftText(new Rect(44, 18, 340, 28), "MISSION CONTROL // 2D ARENA", 13, _cyan, FontStyle.Bold);

            int secs = Mathf.FloorToInt(_telemetry.ElapsedSeconds);
            string clock = $"{secs / 60:00}:{secs % 60:00}";
            DrawCenteredText(new Rect(VirtualW * 0.5f - 100, 18, 200, 28), _telemetry.CurrentCombo >= 2 ? $"{clock}   •   {_telemetry.CurrentCombo}X COMBO" : clock, 14, _gold, FontStyle.Bold);

            if (DrawAccentButton(new Rect(VirtualW - 230, 18, 90, 28), _sound.IsMuted ? "UNMUTE" : "MUTE", new Color(0.45f, 0.55f, 0.7f, 1f)))
            {
                _sound.IsMuted = !_sound.IsMuted;
            }
            if (DrawAccentButton(new Rect(VirtualW - 132, 18, 90, 28), _isPaused ? "RESUME" : "PAUSE", _gold))
            {
                _isPaused = !_isPaused;
            }

            // Fighter Health & Momentum Bars
            DrawFighterHud(new Rect(28, 60, 470, 74), _p, _cyan, false);
            DrawFighterHud(new Rect(VirtualW - 498, 60, 470, 74), _cpu, _crimson, true);

            if (_bannerTimer > 0f)
            {
                DrawPanel(new Rect(VirtualW * 0.5f - 280, 146, 560, 46), new Color(0.02f, 0.05f, 0.09f, 0.92f), _gold);
                DrawCenteredText(new Rect(VirtualW * 0.5f - 280, 146, 560, 46), _bannerText, 22, _gold, FontStyle.Bold);
            }

            if (_pinActive)
            {
                int count = _pinElapsed >= 2.85f ? 3 : (_pinElapsed >= 1.80f ? 2 : (_pinElapsed >= 0.85f ? 1 : 0));
                DrawPanel(new Rect(VirtualW * 0.5f - 190, 220, 380, 130), new Color(0.02f, 0.05f, 0.09f, 0.95f), _pinnerIsPlayer ? _emerald : _crimson);
                DrawCenteredText(new Rect(VirtualW * 0.5f - 190, 232, 380, 44), count == 0 ? "PIN ATTEMPT!" : $"COUNT: {count} / 3", 28, _gold, FontStyle.Bold);
                DrawCenteredText(new Rect(VirtualW * 0.5f - 190, 280, 380, 24), _pinnerIsPlayer ? "HOLD POSITION!" : "TAP [J/K/L/SPACE] TO KICK OUT!", 13, Color.white, FontStyle.Bold);

                float escRatio = Mathf.Clamp01(_escapeProgress / Mathf.Max(0.1f, _kickoutThreshold));
                DrawRect(new Rect(VirtualW * 0.5f - 140, 316, 280, 14), _obsidian);
                DrawRect(new Rect(VirtualW * 0.5f - 140, 316, 280 * escRatio, 14), _pinnerIsPlayer ? _crimson : _emerald);
            }

            // Bottom On-Screen Combat Controls (clickable + keyboard hints)
            float btnY = VirtualH - 66;
            if (DrawAccentButton(new Rect(VirtualW - 560, btnY, 125, 48), "PUNCH [J]", _cyan)) ExecutePlayerCommand(0);
            if (DrawAccentButton(new Rect(VirtualW - 425, btnY, 125, 48), "KICK [K]", new Color(1f, 0.55f, 0f, 1f))) ExecutePlayerCommand(1);
            bool canPin = !_pinActive && _cpu.IsKnockedDown && Vector2.Distance(new Vector2(_p.X, _p.Y), new Vector2(_cpu.X, _cpu.Y)) <= 1.55f;
            if (DrawAccentButton(new Rect(VirtualW - 290, btnY, 125, 48), canPin ? "PIN! [L]" : "GRAPPLE [L]", canPin ? _emerald : _gold)) ExecutePlayerCommand(2);
            if (DrawAccentButton(new Rect(VirtualW - 155, btnY, 127, 48), _p.IsFinisherReady ? "FINISHER [SPC]" : "CHARGING", _p.IsFinisherReady ? _gold : new Color(0.35f, 0.42f, 0.55f, 1f))) ExecutePlayerCommand(3);

            if (_isPaused && !_matchOver)
            {
                DrawRect(new Rect(0, 0, VirtualW, VirtualH), new Color(0f, 0f, 0f, 0.65f));
                Rect modal = new Rect(VirtualW * 0.5f - 180, VirtualH * 0.5f - 120, 360, 240);
                DrawPanel(modal, _slate, _cyan);
                DrawCenteredText(new Rect(modal.x, modal.y + 20, modal.width, 36), "MATCH PAUSED", 24, Color.white, FontStyle.Bold);
                if (DrawSolidButton(new Rect(modal.x + 36, modal.y + 76, 288, 42), "RESUME BOUT", _gold, _obsidian, 15)) _isPaused = false;
                if (DrawAccentButton(new Rect(modal.x + 36, modal.y + 128, 288, 42), "REMATCH", _cyan)) StartMatch();
                if (DrawAccentButton(new Rect(modal.x + 36, modal.y + 180, 288, 42), "ROSTER MENU", _crimson)) ReturnToMenu();
            }

            if (_matchOver)
            {
                DrawRect(new Rect(0, 0, VirtualW, VirtualH), new Color(0f, 0f, 0f, 0.70f));
                Rect modal = new Rect(VirtualW * 0.5f - 240, VirtualH * 0.5f - 180, 480, 360);
                Color acc = _playerWon ? _emerald : _crimson;
                DrawPanel(modal, _slate, acc);
                DrawCenteredText(new Rect(modal.x, modal.y + 22, modal.width, 36), _playerWon ? "CHAMPION CROWNED!" : "DOWN FOR THE 3-COUNT", 26, acc, FontStyle.Bold);
                DrawCenteredText(new Rect(modal.x, modal.y + 62, modal.width, 24), _db.SyncStatusMessage, 12, _cyan, FontStyle.Bold);
                DrawLeftText(new Rect(modal.x + 40, modal.y + 110, 400, 26), $"MATCH TIME: {clock}     •     MAX COMBO: {_telemetry.MaxCombo}X", 14, Color.white, FontStyle.Bold);
                DrawLeftText(new Rect(modal.x + 40, modal.y + 144, 400, 26), $"STRIKES: {_telemetry.StrikesLanded}     •     GRAPPLES: {_telemetry.GrapplesLanded}", 14, Color.white, FontStyle.Bold);
                DrawLeftText(new Rect(modal.x + 40, modal.y + 178, 400, 26), $"DAMAGE DEALT: {_telemetry.PlayerDamageDealt} HP     •     NEAR FALLS: {_telemetry.NearFalls}", 14, _gold, FontStyle.Bold);

                if (DrawSolidButton(new Rect(modal.x + 36, modal.y + 266, 196, 48), "REMATCH [R]", _gold, _obsidian, 15)) StartMatch();
                if (DrawAccentButton(new Rect(modal.x + 248, modal.y + 266, 196, 48), "MENU [ESC]", _cyan)) ReturnToMenu();
            }
        }

        private void DrawFighterHud(Rect r, FighterState f, Color accent, bool alignRight)
        {
            DrawPanel(r, _slate, f.IsFinisherReady ? _gold : new Color(0.25f, 0.35f, 0.48f, 0.8f));
            string hpTxt = $"{Mathf.RoundToInt(f.Hp)}/{Mathf.RoundToInt(f.Profile.MaxHp)}";
            if (!alignRight)
            {
                DrawLeftText(new Rect(r.x + 12, r.y + 6, 300, 22), f.Profile.Name, 14, Color.white, FontStyle.Bold);
                DrawLeftText(new Rect(r.x + r.width - 90, r.y + 6, 80, 22), hpTxt, 13, accent, FontStyle.Bold);
            }
            else
            {
                DrawLeftText(new Rect(r.x + 12, r.y + 6, 90, 22), hpTxt, 13, accent, FontStyle.Bold);
                DrawLeftText(new Rect(r.x + 150, r.y + 6, r.width - 162, 22), f.Profile.Name, 14, Color.white, FontStyle.Bold);
            }

            float barW = r.width - 24f;
            DrawRect(new Rect(r.x + 12, r.y + 32, barW, 14), _obsidian);
            float trailW = barW * f.TrailingHpRatio;
            float hpW = barW * f.HpRatio;
            DrawRect(new Rect(alignRight ? r.x + 12 + (barW - trailW) : r.x + 12, r.y + 32, trailW, 14), new Color(1f, 1f, 1f, 0.55f));
            DrawRect(new Rect(alignRight ? r.x + 12 + (barW - hpW) : r.x + 12, r.y + 32, hpW, 14), f.IsPinVulnerable ? _crimson : accent);

            DrawRect(new Rect(r.x + 12, r.y + 52, barW, 8), _obsidian);
            float momW = barW * Mathf.Clamp01(f.Momentum / 100f);
            DrawRect(new Rect(alignRight ? r.x + 12 + (barW - momW) : r.x + 12, r.y + 52, momW, 8), f.IsFinisherReady ? _gold : accent);
        }

        private void DrawMetricBox(Rect r, string label, string val, Color accent)
        {
            DrawPanel(r, new Color(0.03f, 0.06f, 0.11f, 0.95f), new Color(0.24f, 0.34f, 0.46f, 0.8f));
            DrawCenteredText(new Rect(r.x, r.y + 6, r.width, 18), label, 10, new Color(0.70f, 0.78f, 0.88f, 1f), FontStyle.Bold);
            DrawCenteredText(new Rect(r.x, r.y + 24, r.width, 24), val, 16, accent, FontStyle.Bold);
        }

        private void DrawPanel(Rect r, Color bg, Color border)
        {
            DrawRect(r, bg);
            DrawOutline(r, 1.5f, border);
        }

        private bool DrawAccentButton(Rect r, string text, Color borderCol)
        {
            DrawPanel(r, new Color(0.06f, 0.10f, 0.17f, 0.96f), borderCol);
            DrawCenteredText(r, text, 12, borderCol, FontStyle.Bold);
            return GUI.Button(r, "", GUIStyle.none);
        }

        private bool DrawSolidButton(Rect r, string text, Color bg, Color fg, int size)
        {
            DrawRect(r, bg);
            DrawCenteredText(r, text, size, fg, FontStyle.Bold);
            return GUI.Button(r, "", GUIStyle.none);
        }

        private void DrawRect(Rect rect, Color color)
        {
            Color prev = GUI.color;
            GUI.color = color;
            GUI.DrawTexture(rect, _whiteTex);
            GUI.color = prev;
        }

        private void DrawOutline(Rect r, float t, Color color)
        {
            DrawRect(new Rect(r.x, r.y, r.width, t), color);
            DrawRect(new Rect(r.x, r.yMax - t, r.width, t), color);
            DrawRect(new Rect(r.x, r.y, t, r.height), color);
            DrawRect(new Rect(r.xMax - t, r.y, t, r.height), color);
        }

        private static void DrawCenteredText(Rect r, string text, int size, Color color, FontStyle style)
        {
            GUIStyle s = new GUIStyle(GUI.skin.label) { alignment = TextAnchor.MiddleCenter, fontSize = size, fontStyle = style };
            s.normal.textColor = color;
            GUI.Label(r, text, s);
        }

        private static void DrawLeftText(Rect r, string text, int size, Color color, FontStyle style)
        {
            GUIStyle s = new GUIStyle(GUI.skin.label) { alignment = TextAnchor.MiddleLeft, fontSize = size, fontStyle = style };
            s.normal.textColor = color;
            GUI.Label(r, text, s);
        }
    }
}
