using System.Collections.Generic;
using UnityEngine;

namespace WrestleManiaShowdown
{
    public static class Procedural2DArt
    {
        private static Sprite _squareSprite;
        private static Sprite _circleSprite;

        public static Sprite SquareSprite
        {
            get
            {
                if (_squareSprite == null)
                {
                    Texture2D tex = new Texture2D(4, 4, TextureFormat.RGBA32, false);
                    Color[] cols = new Color[16];
                    for (int i = 0; i < cols.Length; i++) cols[i] = Color.white;
                    tex.SetPixels(cols);
                    tex.Apply();
                    _squareSprite = Sprite.Create(tex, new Rect(0, 0, 4, 4), new Vector2(0.5f, 0.5f), 4f);
                }
                return _squareSprite;
            }
        }

        public static Sprite CircleSprite
        {
            get
            {
                if (_circleSprite == null)
                {
                    const int size = 64;
                    Texture2D tex = new Texture2D(size, size, TextureFormat.RGBA32, false);
                    float r = size * 0.48f;
                    Vector2 c = new Vector2(size * 0.5f, size * 0.5f);
                    for (int y = 0; y < size; y++)
                    {
                        for (int x = 0; x < size; x++)
                        {
                            float d = Vector2.Distance(new Vector2(x + 0.5f, y + 0.5f), c);
                            float alpha = Mathf.Clamp01((r - d) * 1.4f);
                            tex.SetPixel(x, y, new Color(1f, 1f, 1f, alpha));
                        }
                    }
                    tex.Apply();
                    _circleSprite = Sprite.Create(tex, new Rect(0, 0, size, size), new Vector2(0.5f, 0.5f), size);
                }
                return _circleSprite;
            }
        }

        public static SpriteRenderer CreatePart(Transform parent, string name, Sprite sprite, Color color, Vector3 pos, Vector3 scale, int sortingOrder)
        {
            GameObject go = new GameObject(name);
            go.transform.SetParent(parent, false);
            go.transform.localPosition = pos;
            go.transform.localScale = scale;
            SpriteRenderer sr = go.AddComponent<SpriteRenderer>();
            sr.sprite = sprite;
            sr.color = color;
            sr.sortingOrder = sortingOrder;
            return sr;
        }
    }

    public class RingArena2DView
    {
        public readonly Transform Root;
        private readonly LineRenderer[] _topRopes = new LineRenderer[3];
        private readonly LineRenderer[] _bottomRopes = new LineRenderer[3];
        private readonly LineRenderer[] _leftRopes = new LineRenderer[3];
        private readonly LineRenderer[] _rightRopes = new LineRenderer[3];
        private readonly Transform _leftSpotlight;
        private readonly Transform _rightSpotlight;
        private readonly SpriteRenderer _pinTargetRing;

        public const float RingLeft = -5.6f;
        public const float RingRight = 5.6f;
        public const float RingBottom = -2.85f;
        public const float RingTop = 2.05f;

        public RingArena2DView(Texture2D arenaTex)
        {
            GameObject rootGo = new GameObject("Arena2D");
            Root = rootGo.transform;

            Color obsidian = new Color(0.02f, 0.047f, 0.078f, 1f);
            Color cyan = new Color(0f, 0.90f, 1f, 1f);
            Color crimson = new Color(1f, 0.18f, 0.33f, 1f);
            Color gold = new Color(1f, 0.72f, 0f, 1f);

            // Backdrop image if available
            if (arenaTex != null)
            {
                Sprite bgSprite = Sprite.Create(arenaTex, new Rect(0, 0, arenaTex.width, arenaTex.height), new Vector2(0.5f, 0.5f), 100f);
                float scaleX = 22f / bgSprite.bounds.size.x;
                float scaleY = 13f / bgSprite.bounds.size.y;
                float s = Mathf.Max(scaleX, scaleY);
                Procedural2DArt.CreatePart(Root, "Backdrop", bgSprite, new Color(1f, 1f, 1f, 0.24f), new Vector3(0f, 0.2f, 0f), new Vector3(s, s, 1f), -30);
            }

            // Crowd tiers silhouette
            for (int i = 0; i < 24; i++)
            {
                float cx = -7.6f + i * 0.66f;
                float h = 0.5f + ((i * 37) % 5) * 0.08f;
                Procedural2DArt.CreatePart(Root, $"Crowd_{i}", Procedural2DArt.SquareSprite, new Color(0.07f, 0.11f, 0.18f, 0.7f), new Vector3(cx, 3.65f, 0f), new Vector3(0.42f, h, 1f), -22);
            }

            // Dual spotlight cones
            _leftSpotlight = Procedural2DArt.CreatePart(Root, "SpotLeft", Procedural2DArt.SquareSprite, new Color(0f, 0.90f, 1f, 0.08f), new Vector3(-3.0f, 1.5f, 0f), new Vector3(2.2f, 9.5f, 1f), -20).transform;
            _leftSpotlight.localRotation = Quaternion.Euler(0, 0, -22f);
            _rightSpotlight = Procedural2DArt.CreatePart(Root, "SpotRight", Procedural2DArt.SquareSprite, new Color(1f, 0.18f, 0.33f, 0.08f), new Vector3(3.0f, 1.5f, 0f), new Vector3(2.2f, 9.5f, 1f), -20).transform;
            _rightSpotlight.localRotation = Quaternion.Euler(0, 0, 22f);

            // Apron skirt & neon trim
            float ringW = RingRight - RingLeft;
            float ringH = RingTop - RingBottom;
            float midY = (RingTop + RingBottom) * 0.5f;
            Procedural2DArt.CreatePart(Root, "RingApron", Procedural2DArt.SquareSprite, new Color(0.05f, 0.08f, 0.13f, 1f), new Vector3(0f, RingBottom - 0.38f, 0f), new Vector3(ringW + 0.35f, 0.78f, 1f), -12);
            Procedural2DArt.CreatePart(Root, "ApronTrimL", Procedural2DArt.SquareSprite, new Color(cyan.r, cyan.g, cyan.b, 0.65f), new Vector3(-ringW * 0.25f, RingBottom - 0.35f, 0f), new Vector3(ringW * 0.5f, 0.07f, 1f), -11);
            Procedural2DArt.CreatePart(Root, "ApronTrimR", Procedural2DArt.SquareSprite, new Color(crimson.r, crimson.g, crimson.b, 0.65f), new Vector3(ringW * 0.25f, RingBottom - 0.35f, 0f), new Vector3(ringW * 0.5f, 0.07f, 1f), -11);

            // Ring Mat Surface
            Procedural2DArt.CreatePart(Root, "RingMat", Procedural2DArt.SquareSprite, new Color(0.10f, 0.14f, 0.22f, 1f), new Vector3(0f, midY, 0f), new Vector3(ringW, ringH, 1f), -10);
            Procedural2DArt.CreatePart(Root, "RingMatInner", Procedural2DArt.SquareSprite, new Color(0.13f, 0.18f, 0.28f, 0.92f), new Vector3(0f, midY, 0f), new Vector3(ringW - 0.6f, ringH - 0.5f, 1f), -9);

            // Tactical mat grid lines
            Color gridCol = new Color(0.22f, 0.30f, 0.44f, 0.42f);
            for (int i = 1; i <= 7; i++)
            {
                float gx = Mathf.Lerp(RingLeft, RingRight, i / 8f);
                Procedural2DArt.CreatePart(Root, $"GridV_{i}", Procedural2DArt.SquareSprite, gridCol, new Vector3(gx, midY, 0f), new Vector3(0.025f, ringH, 1f), -8);
            }
            for (int j = 1; j <= 4; j++)
            {
                float gy = Mathf.Lerp(RingBottom, RingTop, j / 5f);
                Procedural2DArt.CreatePart(Root, $"GridH_{j}", Procedural2DArt.SquareSprite, gridCol, new Vector3(0f, gy, 0f), new Vector3(ringW, 0.025f, 1f), -8);
            }

            // Center Championship Crest
            Procedural2DArt.CreatePart(Root, "CenterCrestOuter", Procedural2DArt.CircleSprite, new Color(gold.r, gold.g, gold.b, 0.24f), new Vector3(0f, midY, 0f), new Vector3(2.8f, 1.85f, 1f), -7);
            Procedural2DArt.CreatePart(Root, "CenterCrestInner", Procedural2DArt.CircleSprite, new Color(cyan.r, cyan.g, cyan.b, 0.28f), new Vector3(0f, midY, 0f), new Vector3(1.4f, 0.95f, 1f), -6);

            // Pin indicator ring
            _pinTargetRing = Procedural2DArt.CreatePart(Root, "PinTargetRing", Procedural2DArt.CircleSprite, new Color(0f, 0.90f, 0.46f, 0f), Vector3.zero, new Vector3(1.6f, 0.55f, 1f), -5);

            // Turnbuckle posts & pads
            Vector2[] corners =
            {
                new Vector2(RingLeft, RingTop),
                new Vector2(RingRight, RingTop),
                new Vector2(RingLeft, RingBottom),
                new Vector2(RingRight, RingBottom)
            };
            Color[] cornerCols = { cyan, crimson, cyan, crimson };
            for (int c = 0; c < corners.Length; c++)
            {
                bool front = c >= 2;
                int order = front ? 45 : -4;
                Procedural2DArt.CreatePart(Root, $"Post_{c}", Procedural2DArt.SquareSprite, new Color(0.58f, 0.64f, 0.72f, 1f), new Vector3(corners[c].x, corners[c].y + 0.52f, 0f), new Vector3(0.16f, 1.15f, 1f), order);
                Procedural2DArt.CreatePart(Root, $"Pad_{c}", Procedural2DArt.SquareSprite, cornerCols[c], new Vector3(corners[c].x, corners[c].y + 0.56f, 0f), new Vector3(0.24f, 0.70f, 1f), order + 1);
            }

            // 3-tier dynamic ropes
            Color[] ropeCols = { crimson, new Color(0.89f, 0.91f, 0.94f, 1f), cyan };
            for (int tier = 0; tier < 3; tier++)
            {
                _topRopes[tier] = CreateRope($"TopRope_{tier}", ropeCols[tier], -3);
                _leftRopes[tier] = CreateRope($"LeftRope_{tier}", ropeCols[tier], -2);
                _rightRopes[tier] = CreateRope($"RightRope_{tier}", ropeCols[tier], -2);
                _bottomRopes[tier] = CreateRope($"BottomRope_{tier}", ropeCols[tier], 44);
            }
        }

        private LineRenderer CreateRope(string name, Color col, int sortingOrder)
        {
            GameObject go = new GameObject(name);
            go.transform.SetParent(Root, false);
            LineRenderer lr = go.AddComponent<LineRenderer>();
            lr.useWorldSpace = true;
            lr.positionCount = 9;
            lr.startWidth = 0.055f;
            lr.endWidth = 0.055f;
            lr.material = new Material(Shader.Find("Sprites/Default"));
            lr.startColor = col;
            lr.endColor = col;
            lr.sortingOrder = sortingOrder;
            return lr;
        }

        public void UpdateVisuals(float elapsed, float flexL, float flexR, float flexT, float flexB, bool showPinPrompt, Vector2 pinTargetPos)
        {
            float sway = Mathf.Sin(elapsed * 0.9f) * 6f;
            _leftSpotlight.localRotation = Quaternion.Euler(0, 0, -22f + sway);
            _rightSpotlight.localRotation = Quaternion.Euler(0, 0, 22f - sway);

            if (showPinPrompt)
            {
                float pulse = 0.65f + 0.35f * Mathf.Sin(elapsed * 10f);
                _pinTargetRing.transform.position = new Vector3(pinTargetPos.x, pinTargetPos.y, 0f);
                _pinTargetRing.transform.localScale = new Vector3(1.7f * pulse, 0.65f * pulse, 1f);
                _pinTargetRing.color = new Color(0f, 0.90f, 0.46f, 0.55f * pulse);
            }
            else
            {
                _pinTargetRing.color = new Color(0f, 0.90f, 0.46f, 0f);
            }

            for (int tier = 0; tier < 3; tier++)
            {
                float hOff = (tier + 1) * 0.30f;
                SetBentRope(_topRopes[tier], new Vector2(RingLeft, RingTop + hOff), new Vector2(RingRight, RingTop + hOff), new Vector2(0f, flexT * 0.35f));
                SetBentRope(_bottomRopes[tier], new Vector2(RingLeft, RingBottom + hOff), new Vector2(RingRight, RingBottom + hOff), new Vector2(0f, -flexB * 0.35f));
                SetBentRope(_leftRopes[tier], new Vector2(RingLeft, RingBottom + hOff), new Vector2(RingLeft, RingTop + hOff), new Vector2(-flexL * 0.42f, 0f));
                SetBentRope(_rightRopes[tier], new Vector2(RingRight, RingBottom + hOff), new Vector2(RingRight, RingTop + hOff), new Vector2(flexR * 0.42f, 0f));
            }
        }

        private static void SetBentRope(LineRenderer lr, Vector2 a, Vector2 b, Vector2 midOffset)
        {
            Vector2 mid = (a + b) * 0.5f + midOffset;
            for (int i = 0; i < lr.positionCount; i++)
            {
                float t = (float)i / (lr.positionCount - 1);
                float omt = 1f - t;
                Vector2 p = omt * omt * a + 2f * omt * t * mid + t * t * b;
                lr.SetPosition(i, new Vector3(p.x, p.y, 0f));
            }
        }

        public void SetVisible(bool visible)
        {
            if (Root != null) Root.gameObject.SetActive(visible);
        }
    }

    public class WrestlerRig2D
    {
        public readonly Transform Root;
        private readonly Transform _bodyPivot;
        private readonly SpriteRenderer _shadow;
        private readonly SpriteRenderer _ringMarker;
        private readonly SpriteRenderer _finisherAura;
        private readonly Transform _leftLeg;
        private readonly Transform _rightLeg;
        private readonly SpriteRenderer _leftThigh;
        private readonly SpriteRenderer _leftBoot;
        private readonly SpriteRenderer _rightThigh;
        private readonly SpriteRenderer _rightBoot;
        private readonly SpriteRenderer _trunks;
        private readonly SpriteRenderer _belt;
        private readonly SpriteRenderer _torso;
        private readonly SpriteRenderer _strap;
        private readonly SpriteRenderer _head;
        private readonly SpriteRenderer _gear;
        private readonly Transform _backArm;
        private readonly Transform _frontArm;
        private readonly SpriteRenderer _backSleeve;
        private readonly SpriteRenderer _backGlove;
        private readonly SpriteRenderer _frontSleeve;
        private readonly SpriteRenderer _frontGlove;
        private readonly Transform _downedGroup;
        private readonly SpriteRenderer _downedTorso;
        private readonly SpriteRenderer _downedTrunks;
        private readonly SpriteRenderer _downedHead;
        private readonly SpriteRenderer _downedBoots;
        private readonly SpriteRenderer[] _dizzyStars = new SpriteRenderer[3];
        private readonly List<SpriteRenderer> _allParts = new List<SpriteRenderer>();

        public WrestlerRig2D(string name, bool isPlayer)
        {
            GameObject rootGo = new GameObject(name);
            Root = rootGo.transform;

            _shadow = Procedural2DArt.CreatePart(Root, "Shadow", Procedural2DArt.CircleSprite, new Color(0f, 0f, 0f, 0.50f), new Vector3(0f, 0f, 0f), new Vector3(0.95f, 0.28f, 1f), 1);
            Color markerCol = isPlayer ? new Color(0f, 0.90f, 1f, 0.65f) : new Color(1f, 0.18f, 0.33f, 0.65f);
            _ringMarker = Procedural2DArt.CreatePart(Root, "RingMarker", Procedural2DArt.CircleSprite, markerCol, new Vector3(0f, 0f, 0f), new Vector3(0.84f, 0.24f, 1f), 2);
            _finisherAura = Procedural2DArt.CreatePart(Root, "FinisherAura", Procedural2DArt.CircleSprite, new Color(1f, 0.72f, 0f, 0f), new Vector3(0f, 0.02f, 0f), new Vector3(1.25f, 0.38f, 1f), 2);

            _bodyPivot = new GameObject("BodyPivot").transform;
            _bodyPivot.SetParent(Root, false);

            // Legs
            _leftLeg = new GameObject("LeftLeg").transform;
            _leftLeg.SetParent(_bodyPivot, false);
            _leftLeg.localPosition = new Vector3(-0.18f, 0.56f, 0f);
            _leftThigh = Procedural2DArt.CreatePart(_leftLeg, "Thigh", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, -0.22f, 0f), new Vector3(0.18f, 0.42f, 1f), 4);
            _leftBoot = Procedural2DArt.CreatePart(_leftLeg, "Boot", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, -0.44f, 0f), new Vector3(0.20f, 0.20f, 1f), 5);

            _rightLeg = new GameObject("RightLeg").transform;
            _rightLeg.SetParent(_bodyPivot, false);
            _rightLeg.localPosition = new Vector3(0.18f, 0.56f, 0f);
            _rightThigh = Procedural2DArt.CreatePart(_rightLeg, "Thigh", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, -0.22f, 0f), new Vector3(0.18f, 0.42f, 1f), 4);
            _rightBoot = Procedural2DArt.CreatePart(_rightLeg, "Boot", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, -0.44f, 0f), new Vector3(0.20f, 0.20f, 1f), 5);

            // Back arm
            _backArm = new GameObject("BackArm").transform;
            _backArm.SetParent(_bodyPivot, false);
            _backArm.localPosition = new Vector3(-0.30f, 1.16f, 0f);
            _backSleeve = Procedural2DArt.CreatePart(_backArm, "Arm", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, -0.22f, 0f), new Vector3(0.16f, 0.42f, 1f), 3);
            _backGlove = Procedural2DArt.CreatePart(_backArm, "Glove", Procedural2DArt.CircleSprite, Color.white, new Vector3(0f, -0.44f, 0f), new Vector3(0.20f, 0.20f, 1f), 4);

            // Torso & Trunks
            _trunks = Procedural2DArt.CreatePart(_bodyPivot, "Trunks", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, 0.62f, 0f), new Vector3(0.56f, 0.28f, 1f), 6);
            _belt = Procedural2DArt.CreatePart(_bodyPivot, "Belt", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, 0.72f, 0f), new Vector3(0.58f, 0.08f, 1f), 7);
            _torso = Procedural2DArt.CreatePart(_bodyPivot, "Torso", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, 1.00f, 0f), new Vector3(0.62f, 0.54f, 1f), 6);
            _strap = Procedural2DArt.CreatePart(_bodyPivot, "Strap", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, 1.00f, 0f), new Vector3(0.16f, 0.56f, 1f), 7);
            _strap.transform.localRotation = Quaternion.Euler(0, 0, -28f);

            // Head & Gear
            _head = Procedural2DArt.CreatePart(_bodyPivot, "Head", Procedural2DArt.CircleSprite, Color.white, new Vector3(0f, 1.44f, 0f), new Vector3(0.42f, 0.42f, 1f), 8);
            _gear = Procedural2DArt.CreatePart(_bodyPivot, "Gear", Procedural2DArt.SquareSprite, Color.white, new Vector3(0.06f, 1.48f, 0f), new Vector3(0.30f, 0.14f, 1f), 9);

            // Front arm
            _frontArm = new GameObject("FrontArm").transform;
            _frontArm.SetParent(_bodyPivot, false);
            _frontArm.localPosition = new Vector3(0.30f, 1.16f, 0f);
            _frontSleeve = Procedural2DArt.CreatePart(_frontArm, "Arm", Procedural2DArt.SquareSprite, Color.white, new Vector3(0f, -0.22f, 0f), new Vector3(0.17f, 0.44f, 1f), 9);
            _frontGlove = Procedural2DArt.CreatePart(_frontArm, "Glove", Procedural2DArt.CircleSprite, Color.white, new Vector3(0f, -0.45f, 0f), new Vector3(0.22f, 0.22f, 1f), 10);

            // Downed pose
            _downedGroup = new GameObject("DownedGroup").transform;
            _downedGroup.SetParent(Root, false);
            _downedTorso = Procedural2DArt.CreatePart(_downedGroup, "DownedTorso", Procedural2DArt.SquareSprite, Color.white, new Vector3(-0.10f, 0.18f, 0f), new Vector3(0.88f, 0.28f, 1f), 6);
            _downedTrunks = Procedural2DArt.CreatePart(_downedGroup, "DownedTrunks", Procedural2DArt.SquareSprite, Color.white, new Vector3(0.05f, 0.18f, 0f), new Vector3(0.30f, 0.30f, 1f), 7);
            _downedBoots = Procedural2DArt.CreatePart(_downedGroup, "DownedBoots", Procedural2DArt.SquareSprite, Color.white, new Vector3(0.52f, 0.18f, 0f), new Vector3(0.32f, 0.22f, 1f), 7);
            _downedHead = Procedural2DArt.CreatePart(_downedGroup, "DownedHead", Procedural2DArt.CircleSprite, Color.white, new Vector3(-0.62f, 0.22f, 0f), new Vector3(0.34f, 0.34f, 1f), 8);

            for (int i = 0; i < 3; i++)
            {
                _dizzyStars[i] = Procedural2DArt.CreatePart(_downedGroup, $"Star_{i}", Procedural2DArt.CircleSprite, new Color(1f, 0.72f, 0f, 1f), Vector3.zero, new Vector3(0.11f, 0.11f, 1f), 11);
            }

            _allParts.AddRange(new[]
            {
                _leftThigh, _leftBoot, _rightThigh, _rightBoot,
                _backSleeve, _backGlove, _trunks, _belt, _torso, _strap,
                _head, _gear, _frontSleeve, _frontGlove,
                _downedTorso, _downedTrunks, _downedBoots, _downedHead
            });
        }

        public void Sync(FighterState f, float elapsed, int sortingBase)
        {
            Root.position = new Vector3(f.X, f.Y, 0f);

            float shadowScale = Mathf.Clamp(1f - f.Z * 0.25f, 0.45f, 1f);
            _shadow.transform.localScale = new Vector3(0.95f * shadowScale, 0.28f * shadowScale, 1f);

            if (f.IsFinisherReady && !f.IsKnockedDown && f.Action != FighterAction.Pinned)
            {
                float pulse = 0.65f + 0.35f * Mathf.Sin(elapsed * 11f);
                _finisherAura.color = new Color(1f, 0.72f, 0f, 0.45f * pulse);
                _finisherAura.transform.localScale = new Vector3(1.25f * pulse, 0.40f * pulse, 1f);
            }
            else
            {
                _finisherAura.color = new Color(1f, 0.72f, 0f, 0f);
            }

            bool flash = f.HitFlashTimer > 0f;
            Color primary = flash ? Color.white : f.Profile.PrimaryColor;
            Color secondary = flash ? Color.white : f.Profile.SecondaryColor;
            Color skin = flash ? Color.white : f.Profile.SkinTone;

            bool downed = f.Action == FighterAction.KnockedDown || f.Action == FighterAction.Pinned || f.Action == FighterAction.Defeated;
            _bodyPivot.gameObject.SetActive(!downed);
            _downedGroup.gameObject.SetActive(downed);

            float dir = f.FacingRight ? 1f : -1f;

            if (downed)
            {
                _downedGroup.localPosition = new Vector3(0f, f.Z, 0f);
                _downedTorso.color = skin;
                _downedTrunks.color = primary;
                _downedBoots.color = primary;
                _downedHead.color = f.Profile.Gear == GearStyle.CyberMask ? primary : skin;
                bool showStars = f.Action == FighterAction.KnockedDown;
                for (int i = 0; i < 3; i++)
                {
                    _dizzyStars[i].gameObject.SetActive(showStars);
                    if (showStars)
                    {
                        float a = elapsed * 4.5f + i * (Mathf.PI * 2f / 3f);
                        _dizzyStars[i].transform.localPosition = new Vector3(-0.62f + Mathf.Cos(a) * 0.28f, 0.50f + Mathf.Sin(a) * 0.09f, 0f);
                    }
                }
            }
            else
            {
                float bob = f.Action switch
                {
                    FighterAction.Idle => Mathf.Sin(elapsed * 4.5f) * 0.03f,
                    FighterAction.Move => Mathf.Abs(Mathf.Sin(f.WalkPhase)) * 0.06f,
                    FighterAction.Victory => Mathf.Abs(Mathf.Sin(elapsed * 7f)) * 0.14f,
                    _ => 0f
                };

                _bodyPivot.localPosition = new Vector3(0f, f.Z + bob, 0f);
                _bodyPivot.localScale = new Vector3(dir, 1f, 1f);

                float rotZ = f.Action switch
                {
                    FighterAction.Pinning => -52f,
                    FighterAction.HitStun => 16f,
                    FighterAction.Finisher => -360f * Mathf.Clamp01(f.ActionTimer / Mathf.Max(0.1f, f.ActionDuration)),
                    _ => 0f
                };
                _bodyPivot.localRotation = Quaternion.Euler(0f, 0f, rotZ);

                _leftThigh.color = skin;
                _rightThigh.color = skin;
                _leftBoot.color = primary;
                _rightBoot.color = primary;
                _trunks.color = primary;
                _belt.color = secondary;
                _torso.color = skin;
                _strap.gameObject.SetActive(f.Profile.Gear == GearStyle.PowerArmor || f.Profile.Gear == GearStyle.ViperCrest);
                _strap.color = primary;
                _head.color = f.Profile.Gear == GearStyle.CyberMask ? primary : skin;
                _gear.color = secondary;
                _backSleeve.color = skin;
                _frontSleeve.color = skin;
                _backGlove.color = secondary;
                _frontGlove.color = primary;

                float stride = f.Action == FighterAction.Move ? Mathf.Sin(f.WalkPhase) * 28f : 0f;
                _leftLeg.localRotation = Quaternion.Euler(0, 0, stride);
                _rightLeg.localRotation = Quaternion.Euler(0, 0, f.Action == FighterAction.Kick ? 88f : -stride);

                float frontAngle = f.Action switch
                {
                    FighterAction.Punch => f.ComboStep == 2 ? 105f : 86f,
                    FighterAction.GrappleSlam => 128f,
                    FighterAction.Victory => 155f,
                    _ => 22f
                };
                float backAngle = f.Action switch
                {
                    FighterAction.Victory => -155f,
                    FighterAction.GrappleSlam => 110f,
                    _ => -20f
                };
                _frontArm.localRotation = Quaternion.Euler(0, 0, frontAngle);
                _backArm.localRotation = Quaternion.Euler(0, 0, backAngle);
            }

            foreach (var sr in _allParts)
            {
                if (sr != null)
                {
                    int localOffset = sr.sortingOrder % 12;
                    sr.sortingOrder = sortingBase + localOffset;
                }
            }
        }

        public void SetVisible(bool visible)
        {
            if (Root != null) Root.gameObject.SetActive(visible);
        }
    }

    public class ShockwaveEffect2D
    {
        public readonly Transform Transform;
        private readonly SpriteRenderer _sr;
        private readonly Color _color;
        private readonly float _maxScale;
        private float _age;
        private const float Duration = 0.35f;

        public bool IsDead => _age >= Duration;

        public ShockwaveEffect2D(Vector2 pos, Color col, float maxScale)
        {
            _color = col;
            _maxScale = maxScale;
            GameObject go = new GameObject("ImpactWave");
            Transform = go.transform;
            Transform.position = new Vector3(pos.x, pos.y, 0f);
            _sr = go.AddComponent<SpriteRenderer>();
            _sr.sprite = Procedural2DArt.CircleSprite;
            _sr.sortingOrder = 35;
        }

        public void Step(float dt)
        {
            _age += dt;
            float p = Mathf.Clamp01(_age / Duration);
            float s = _maxScale * (0.25f + p * 0.85f);
            Transform.localScale = new Vector3(s, s * 0.65f, 1f);
            _sr.color = new Color(_color.r, _color.g, _color.b, (1f - p) * 0.55f);
        }
    }

    public class FloatingPopup2D
    {
        public readonly Transform Transform;
        private readonly TextMesh _tm;
        private readonly Color _color;
        private float _age;
        private const float Duration = 0.72f;

        public bool IsDead => _age >= Duration;

        public FloatingPopup2D(Vector2 pos, string text, Color col, int fontSize)
        {
            _color = col;
            GameObject go = new GameObject("DamagePopup");
            Transform = go.transform;
            Transform.position = new Vector3(pos.x, pos.y, 0f);
            Transform.localScale = Vector3.one * 0.08f;
            _tm = go.AddComponent<TextMesh>();
            _tm.text = text;
            _tm.fontSize = fontSize;
            _tm.fontStyle = FontStyle.Bold;
            _tm.alignment = TextAlignment.Center;
            _tm.anchor = TextAnchor.MiddleCenter;
            _tm.color = col;
            var mr = go.GetComponent<MeshRenderer>();
            if (mr != null) mr.sortingOrder = 60;
        }

        public void Step(float dt)
        {
            _age += dt;
            Transform.position += new Vector3(0f, 1.35f * dt, 0f);
            float p = Mathf.Clamp01(_age / Duration);
            _tm.color = new Color(_color.r, _color.g, _color.b, 1f - p * p);
        }
    }
}
