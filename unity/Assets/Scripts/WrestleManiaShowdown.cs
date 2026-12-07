using UnityEngine;

namespace WrestleManiaShowdown
{
    public enum FighterAction
    {
        Idle,
        Move,
        Punch,
        Kick,
        Grapple,
        Finisher,
        KnockedDown,
        Pinning,
        Pinned
    }

    public class FighterState
    {
        public float X;
        public float Y;
        public float Z;
        public float Vz;
        public bool FacingRight = true;
        public bool IsPlayer = true;
        public float Hp = 120f;
        public float MaxHp = 120f;
        public float Momentum = 0f;
        public FighterAction Action = FighterAction.Idle;
        public float Timer = 0f;
        public float Duration = 0f;
        public float KnockTimer = 0f;
        public bool HitApplied = false;
        public Color GearColor;
    }

    public class WrestleManiaGame : MonoBehaviour
    {
        private const float VirtualW = 1100f;
        private const float VirtualH = 680f;

        private Texture2D _whiteTex;
        private Texture2D _logoTex;
        private Texture2D _arenaTex;

        private bool _inMenu = true;
        private bool _matchOver = false;
        private bool _playerWon = false;

        private FighterState _p;
        private FighterState _cpu;

        private bool _pinActive = false;
        private bool _pinnerIsPlayer = true;
        private float _pinElapsed = 0f;
        private float _escapeProgress = 0f;
        private float _aiThink = 0.2f;

        private string _bannerText = "SHOWDOWN BEGINS!";
        private float _bannerTimer = 1.6f;

        private readonly Color _obsidian = new Color(5f / 255f, 12f / 255f, 20f / 255f, 1f);
        private readonly Color _cyan = new Color(0f, 229f / 255f, 1f, 1f);
        private readonly Color _crimson = new Color(1f, 46f / 255f, 84f / 255f, 1f);
        private readonly Color _gold = new Color(1f, 184f / 255f, 0f, 1f);
        private readonly Color _emerald = new Color(0f, 230f / 255f, 118f / 255f, 1f);

        private static bool _bootstrapped = false;

        [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
        private static void Bootstrap()
        {
            if (_bootstrapped) return;
            _bootstrapped = true;

            if (Camera.main == null)
            {
                var camObj = new GameObject("Main Camera");
                var cam = camObj.AddComponent<Camera>();
                cam.tag = "MainCamera";
                cam.clearFlags = CameraClearFlags.SolidColor;
                cam.backgroundColor = new Color(5f / 255f, 12f / 255f, 20f / 255f, 1f);
            }
            else
            {
                Camera.main.clearFlags = CameraClearFlags.SolidColor;
                Camera.main.backgroundColor = new Color(5f / 255f, 12f / 255f, 20f / 255f, 1f);
            }

            var host = new GameObject("WrestleManiaShowdown");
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
            ResetMatch();
        }

        private void OnDestroy()
        {
            if (_whiteTex != null) Destroy(_whiteTex);
        }

        private void ResetMatch()
        {
            _p = new FighterState { X = 340f, Y = 410f, FacingRight = true, IsPlayer = true, GearColor = _cyan };
            _cpu = new FighterState { X = 760f, Y = 410f, FacingRight = false, IsPlayer = false, GearColor = _crimson };
            _pinActive = false;
            _pinElapsed = 0f;
            _escapeProgress = 0f;
            _matchOver = false;
            TriggerBanner("FIGHT!", 1.4f);
        }

        private void TriggerBanner(string msg, float duration = 1.3f)
        {
            _bannerText = msg;
            _bannerTimer = duration;
        }

        private void Update()
        {
            float dt = Mathf.Min(Time.deltaTime, 0.05f);

            if (_inMenu)
            {
                if (Input.GetKeyDown(KeyCode.Return) || Input.GetKeyDown(KeyCode.Space))
                {
                    ResetMatch();
                    _inMenu = false;
                }
                return;
            }

            if (_matchOver)
            {
                if (Input.GetKeyDown(KeyCode.R) || Input.GetKeyDown(KeyCode.Return)) ResetMatch();
                if (Input.GetKeyDown(KeyCode.Escape)) _inMenu = true;
                return;
            }

            if (_bannerTimer > 0f) _bannerTimer -= dt;

            if (_pinActive)
            {
                _pinElapsed += dt;
                if (!_pinnerIsPlayer && (Input.GetKeyDown(KeyCode.J) || Input.GetKeyDown(KeyCode.K) || Input.GetKeyDown(KeyCode.L) || Input.GetKeyDown(KeyCode.Space)))
                {
                    _escapeProgress += 0.22f * (0.4f + (_p.Hp / _p.MaxHp));
                }

                if (_pinnerIsPlayer)
                {
                    float rate = (_cpu.Hp / _cpu.MaxHp <= 0.12f) ? 0.05f : ((_cpu.Hp / _cpu.MaxHp <= 0.30f) ? 0.45f : 1.1f);
                    _escapeProgress += rate * dt;
                }

                if (_escapeProgress >= 1f && _pinElapsed < 2.85f)
                {
                    _pinActive = false;
                    FighterState esc = _pinnerIsPlayer ? _cpu : _p;
                    FighterState pinr = _pinnerIsPlayer ? _p : _cpu;
                    esc.Action = FighterAction.Idle;
                    pinr.Action = FighterAction.Idle;
                    pinr.X += (pinr.X >= esc.X ? 90f : -90f);
                    TriggerBanner("KICK OUT!");
                }
                else if (_pinElapsed >= 2.85f)
                {
                    _pinActive = false;
                    _matchOver = true;
                    _playerWon = _pinnerIsPlayer;
                    TriggerBanner(_playerWon ? "3! NEW CHAMPION!" : "3! DEFEAT!", 3f);
                }
                return;
            }

            UpdatePlayerInput(dt);
            UpdateCpuAi(dt);
            StepFighter(_p, _cpu, dt);
            StepFighter(_cpu, _p, dt);
        }

        private void UpdatePlayerInput(float dt)
        {
            if (_p.Action != FighterAction.Idle && _p.Action != FighterAction.Move) return;

            float mx = (Input.GetKey(KeyCode.D) || Input.GetKey(KeyCode.RightArrow) ? 1f : 0f)
                     - (Input.GetKey(KeyCode.A) || Input.GetKey(KeyCode.LeftArrow) ? 1f : 0f);
            float my = (Input.GetKey(KeyCode.S) || Input.GetKey(KeyCode.DownArrow) ? 1f : 0f)
                     - (Input.GetKey(KeyCode.W) || Input.GetKey(KeyCode.UpArrow) ? 1f : 0f);

            _p.X = Mathf.Clamp(_p.X + mx * 300f * dt, 140f, 960f);
            _p.Y = Mathf.Clamp(_p.Y + my * 230f * dt, 240f, 560f);
            _p.Action = (mx != 0f || my != 0f) ? FighterAction.Move : FighterAction.Idle;
            _p.FacingRight = (mx != 0f) ? mx > 0f : (_cpu.X >= _p.X);

            if (Input.GetKeyDown(KeyCode.J)) StartAttack(_p, FighterAction.Punch, 0.25f);
            else if (Input.GetKeyDown(KeyCode.K)) StartAttack(_p, FighterAction.Kick, 0.34f);
            else if (Input.GetKeyDown(KeyCode.L))
            {
                float dist = Mathf.Sqrt(Mathf.Pow(_cpu.X - _p.X, 2f) + Mathf.Pow(_cpu.Y - _p.Y, 2f));
                if (_cpu.Action == FighterAction.KnockedDown && dist < 110f)
                {
                    _pinActive = true;
                    _pinnerIsPlayer = true;
                    _pinElapsed = 0f;
                    _escapeProgress = 0f;
                    _p.Action = FighterAction.Pinning;
                    _cpu.Action = FighterAction.Pinned;
                    TriggerBanner("PIN ATTEMPT!");
                }
                else
                {
                    StartAttack(_p, FighterAction.Grapple, 0.45f);
                }
            }
            else if (Input.GetKeyDown(KeyCode.Space) && _p.Momentum >= 100f)
            {
                StartAttack(_p, FighterAction.Finisher, 0.6f);
                _p.Momentum = 0f;
                _p.Vz = 260f;
                TriggerBanner("FINISHER!");
            }
        }

        private void UpdateCpuAi(float dt)
        {
            if (_cpu.Action != FighterAction.Idle && _cpu.Action != FighterAction.Move) return;

            float dx = _p.X - _cpu.X;
            float dy = _p.Y - _cpu.Y;
            float dist = Mathf.Max(1f, Mathf.Sqrt(dx * dx + dy * dy));
            _cpu.FacingRight = dx >= 0f;

            if (_p.Action == FighterAction.KnockedDown && _p.Hp / _p.MaxHp <= 0.35f)
            {
                if (dist < 95f)
                {
                    _pinActive = true;
                    _pinnerIsPlayer = false;
                    _pinElapsed = 0f;
                    _escapeProgress = 0f;
                    _cpu.Action = FighterAction.Pinning;
                    _p.Action = FighterAction.Pinned;
                    TriggerBanner("TAP TO KICK OUT!");
                }
                else
                {
                    _cpu.X += (dx / dist) * 260f * dt;
                    _cpu.Y += (dy / dist) * 200f * dt;
                    _cpu.Action = FighterAction.Move;
                }
            }
            else if (dist > 95f)
            {
                _cpu.X += (dx / dist) * 220f * dt;
                _cpu.Y += (dy / dist) * 180f * dt;
                _cpu.Action = FighterAction.Move;
            }
            else
            {
                _aiThink -= dt;
                if (_aiThink <= 0f)
                {
                    _aiThink = 0.38f;
                    if (_cpu.Momentum >= 100f)
                    {
                        StartAttack(_cpu, FighterAction.Finisher, 0.6f);
                        _cpu.Momentum = 0f;
                    }
                    else if (Random.Range(0, 3) == 0) StartAttack(_cpu, FighterAction.Grapple, 0.45f);
                    else if (Random.Range(0, 2) == 0) StartAttack(_cpu, FighterAction.Kick, 0.34f);
                    else StartAttack(_cpu, FighterAction.Punch, 0.25f);
                }
            }
        }

        private static void StartAttack(FighterState f, FighterAction action, float duration)
        {
            f.Action = action;
            f.Timer = 0f;
            f.Duration = duration;
            f.HitApplied = false;
        }

        private void StepFighter(FighterState a, FighterState d, float dt)
        {
            if (a.Z > 0f || a.Vz > 0f)
            {
                a.Z += a.Vz * dt;
                a.Vz -= 900f * dt;
                if (a.Z <= 0f) { a.Z = 0f; a.Vz = 0f; }
            }

            if (a.Action == FighterAction.KnockedDown)
            {
                a.KnockTimer -= dt;
                if (a.KnockTimer <= 0f)
                {
                    a.Action = FighterAction.Idle;
                    if (a.Hp <= 0f) a.Hp = 10f;
                }
                return;
            }

            if (a.Action == FighterAction.Punch || a.Action == FighterAction.Kick ||
                a.Action == FighterAction.Grapple || a.Action == FighterAction.Finisher)
            {
                a.Timer += dt;
                if (!a.HitApplied && a.Timer >= a.Duration * 0.4f && d.Action != FighterAction.KnockedDown)
                {
                    float range = a.Action == FighterAction.Finisher ? 145f : 112f;
                    if (Mathf.Abs(d.X - a.X) <= range && Mathf.Abs(d.Y - a.Y) <= 55f)
                    {
                        a.HitApplied = true;
                        float dmg = a.Action == FighterAction.Finisher ? 34f :
                                    (a.Action == FighterAction.Grapple ? 19f :
                                    (a.Action == FighterAction.Kick ? 13f : 8f));
                        d.Hp = Mathf.Max(0f, d.Hp - dmg);
                        if (a.Action != FighterAction.Finisher)
                        {
                            a.Momentum = Mathf.Min(100f, a.Momentum + dmg * 1.1f);
                        }
                        if (a.Action == FighterAction.Grapple || a.Action == FighterAction.Finisher || d.Hp / d.MaxHp <= 0.45f)
                        {
                            d.Action = FighterAction.KnockedDown;
                            d.KnockTimer = d.Hp <= 0f ? 5.5f : 3.2f;
                            if (a.IsPlayer && d.Hp / d.MaxHp <= 0.35f) TriggerBanner("KNOCKDOWN! PIN NOW [L]");
                        }
                    }
                }
                if (a.Timer >= a.Duration) a.Action = FighterAction.Idle;
            }
        }

        private void OnGUI()
        {
            Matrix4x4 prevMatrix = GUI.matrix;
            float sx = Screen.width / VirtualW;
            float sy = Screen.height / VirtualH;
            GUI.matrix = Matrix4x4.TRS(Vector3.zero, Quaternion.identity, new Vector3(sx, sy, 1f));

            DrawRect(new Rect(0, 0, VirtualW, VirtualH), _obsidian);
            if (_arenaTex != null)
            {
                Color prev = GUI.color;
                GUI.color = new Color(1f, 1f, 1f, _inMenu ? 0.42f : 0.22f);
                GUI.DrawTexture(new Rect(0, 0, VirtualW, VirtualH), _arenaTex, ScaleMode.ScaleAndCrop);
                GUI.color = prev;
                DrawRect(new Rect(0, 0, VirtualW, VirtualH), new Color(_obsidian.r, _obsidian.g, _obsidian.b, _inMenu ? 0.56f : 0.72f));
            }

            if (_inMenu)
            {
                DrawMenu();
            }
            else
            {
                DrawArena();
            }

            GUI.matrix = prevMatrix;
        }

        private void DrawMenu()
        {
            if (_logoTex != null)
            {
                GUI.DrawTexture(new Rect((VirtualW - 230f) * 0.5f, 56f, 230f, 230f), _logoTex, ScaleMode.ScaleToFit);
            }

            DrawCenteredText(new Rect(0, 306f, VirtualW, 56f), "WRESTLEMANIA SHOWDOWN", 38, _gold, FontStyle.Bold);
            DrawCenteredText(new Rect(0, 362f, VirtualW, 30f), "UNITY 2D WRESTLING ENGINE // MISSION CONTROL", 18, _cyan, FontStyle.Bold);

            DrawRect(new Rect(120f, 420f, VirtualW - 240f, 58f), new Color(12f / 255f, 22f / 255f, 36f / 255f, 0.9f));
            DrawCenteredText(new Rect(120f, 434f, VirtualW - 240f, 30f),
                "MOVE: WASD / ARROWS   |   PUNCH: J   |   KICK: K   |   GRAPPLE / PIN: L   |   FINISHER: SPACE",
                15, Color.white, FontStyle.Normal);

            GUIStyle btnStyle = new GUIStyle(GUI.skin.button)
            {
                fontSize = 22,
                fontStyle = FontStyle.Bold
            };
            btnStyle.normal.textColor = _obsidian;
            Color prevBg = GUI.backgroundColor;
            GUI.backgroundColor = _gold;
            if (GUI.Button(new Rect((VirtualW - 320f) * 0.5f, 520f, 320f, 56f), "ENTER THE RING [ENTER]", btnStyle))
            {
                ResetMatch();
                _inMenu = false;
            }
            GUI.backgroundColor = prevBg;
        }

        private void DrawArena()
        {
            // Ring mat & corner posts
            DrawRect(new Rect(110f, 210f, 880f, 380f), new Color(22f / 255f, 30f / 255f, 46f / 255f, 0.96f));
            DrawOutline(new Rect(110f, 210f, 880f, 380f), 4f, _cyan);
            DrawRect(new Rect(102f, 202f, 16f, 16f), _cyan);
            DrawRect(new Rect(982f, 202f, 16f, 16f), _crimson);
            DrawRect(new Rect(102f, 582f, 16f, 16f), _cyan);
            DrawRect(new Rect(982f, 582f, 16f, 16f), _crimson);

            if (_p.Y <= _cpu.Y) { DrawFighter(_p); DrawFighter(_cpu); }
            else { DrawFighter(_cpu); DrawFighter(_p); }

            // HUD
            DrawRect(new Rect(40f, 24f, 420f, 68f), new Color(15f / 255f, 20f / 255f, 30f / 255f, 0.92f));
            DrawLeftText(new Rect(54f, 30f, 200f, 22f), "PLAYER 1", 15, _cyan, FontStyle.Bold);
            DrawRect(new Rect(54f, 54f, 380f * (_p.Hp / _p.MaxHp), 14f), _cyan);
            DrawRect(new Rect(54f, 74f, 380f * (_p.Momentum / 100f), 7f), _gold);

            DrawRect(new Rect(640f, 24f, 420f, 68f), new Color(15f / 255f, 20f / 255f, 30f / 255f, 0.92f));
            DrawLeftText(new Rect(960f, 30f, 90f, 22f), "CPU RIVAL", 15, _crimson, FontStyle.Bold);
            DrawRect(new Rect(654f, 54f, 380f * (_cpu.Hp / _cpu.MaxHp), 14f), _crimson);
            DrawRect(new Rect(654f, 74f, 380f * (_cpu.Momentum / 100f), 7f), _gold);

            if (_pinActive)
            {
                int count = _pinElapsed >= 1.8f ? 2 : (_pinElapsed >= 0.85f ? 1 : 0);
                DrawCenteredText(new Rect(0, 145f, VirtualW, 40f), $"PIN COUNT: {count} / 3", 32, _gold, FontStyle.Bold);
            }

            if (_bannerTimer > 0f)
            {
                DrawCenteredText(new Rect(0, 108f, VirtualW, 40f), _bannerText, 28, _gold, FontStyle.Bold);
            }

            if (_matchOver)
            {
                DrawRect(new Rect(310f, 260f, 480f, 150f), new Color(10f / 255f, 14f / 255f, 22f / 255f, 0.94f));
                DrawOutline(new Rect(310f, 260f, 480f, 150f), 2f, _gold);
                DrawCenteredText(new Rect(310f, 285f, 480f, 40f),
                    _playerWon ? "VICTORY BY PINFALL!" : "DEFEAT BY PINFALL!",
                    28, _playerWon ? _emerald : _crimson, FontStyle.Bold);
                DrawCenteredText(new Rect(310f, 350f, 480f, 30f),
                    "PRESS [R] REMATCH  |  [ESC] MENU", 18, Color.white, FontStyle.Normal);
            }
        }

        private void DrawFighter(FighterState f)
        {
            DrawRect(new Rect(f.X - 24f, f.Y - 2f, 48f, 10f), new Color(0f, 0f, 0f, 0.55f));
            float fy = f.Y - f.Z;
            Color skin = new Color(220f / 255f, 170f / 255f, 135f / 255f, 1f);

            if (f.Action == FighterAction.KnockedDown || f.Action == FighterAction.Pinned)
            {
                DrawRect(new Rect(f.X - 35f, fy - 14f, 70f, 20f), f.GearColor);
                DrawRect(new Rect(f.X - 52f, fy - 14f, 16f, 16f), skin);
            }
            else
            {
                DrawRect(new Rect(f.X - 16f, fy - 56f, 32f, 42f), f.GearColor);
                DrawRect(new Rect(f.X - 11f, fy - 78f, 22f, 22f), skin);
                float dir = f.FacingRight ? 1f : -1f;
                if (f.Action == FighterAction.Punch)
                {
                    DrawRect(new Rect(dir > 0f ? f.X : f.X - 48f, fy - 48f, 48f, 8f), Color.white);
                }
                else if (f.Action == FighterAction.Kick)
                {
                    DrawRect(new Rect(dir > 0f ? f.X : f.X - 52f, fy - 32f, 52f, 9f), _gold);
                }
            }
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
            GUIStyle s = new GUIStyle(GUI.skin.label)
            {
                alignment = TextAnchor.MiddleCenter,
                fontSize = size,
                fontStyle = style
            };
            s.normal.textColor = color;
            GUI.Label(r, text, s);
        }

        private static void DrawLeftText(Rect r, string text, int size, Color color, FontStyle style)
        {
            GUIStyle s = new GUIStyle(GUI.skin.label)
            {
                alignment = TextAnchor.MiddleLeft,
                fontSize = size,
                fontStyle = style
            };
            s.normal.textColor = color;
            GUI.Label(r, text, s);
        }
    }
}
