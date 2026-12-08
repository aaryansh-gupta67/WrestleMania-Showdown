using System;
using UnityEngine;

namespace WrestleManiaShowdown
{
    public enum DifficultyLevel
    {
        Rookie = 0,
        Contender = 1,
        Legend = 2
    }

    public enum GearStyle
    {
        PowerArmor = 0,
        CyberMask = 1,
        BrawlerMohawk = 2,
        ViperCrest = 3
    }

    public enum FighterAction
    {
        Idle,
        Move,
        Punch,
        Kick,
        GrappleSlam,
        Finisher,
        HitStun,
        KnockedDown,
        Pinning,
        Pinned,
        KickoutBurst,
        Victory,
        Defeated
    }

    [Serializable]
    public class SuperstarProfile
    {
        public string Id;
        public string Name;
        public string Moniker;
        public string StyleTag;
        public string FinisherName;
        public float MaxHp;
        public float MoveSpeed;
        public float StrikePower;
        public float GrapplePower;
        public GearStyle Gear;
        public Color PrimaryColor;
        public Color SecondaryColor;
        public Color SkinTone;
        public int SpeedStat;
        public int PowerStat;
        public int TechStat;
    }

    public static class SuperstarRoster
    {
        public static readonly SuperstarProfile[] All = new SuperstarProfile[]
        {
            new SuperstarProfile
            {
                Id = "apex",
                Name = "TITAN VANCE",
                Moniker = "APEX PROTOCOL",
                StyleTag = "POWERHOUSE",
                FinisherName = "ORBITAL POWERBOMB",
                MaxHp = 125f,
                MoveSpeed = 4.6f,
                StrikePower = 1.05f,
                GrapplePower = 1.25f,
                Gear = GearStyle.PowerArmor,
                PrimaryColor = new Color(0f, 0.90f, 1f, 1f),
                SecondaryColor = new Color(1f, 0.72f, 0f, 1f),
                SkinTone = new Color(0.85f, 0.64f, 0.49f, 1f),
                SpeedStat = 76,
                PowerStat = 94,
                TechStat = 82
            },
            new SuperstarProfile
            {
                Id = "spectre",
                Name = "SPECTRE ZERO",
                Moniker = "CYBER LUCHADOR",
                StyleTag = "HIGH FLYER",
                FinisherName = "450 HYPER SPLASH",
                MaxHp = 105f,
                MoveSpeed = 5.6f,
                StrikePower = 1.0f,
                GrapplePower = 0.98f,
                Gear = GearStyle.CyberMask,
                PrimaryColor = new Color(0.22f, 0.74f, 0.97f, 1f),
                SecondaryColor = new Color(0f, 0.90f, 0.46f, 1f),
                SkinTone = new Color(0.79f, 0.55f, 0.41f, 1f),
                SpeedStat = 98,
                PowerStat = 78,
                TechStat = 92
            },
            new SuperstarProfile
            {
                Id = "kane",
                Name = "IRONCLAD KANE",
                Moniker = "HEAVY ARTILLERY",
                StyleTag = "JUGGERNAUT",
                FinisherName = "REACTOR CHOKESLAM",
                MaxHp = 140f,
                MoveSpeed = 4.1f,
                StrikePower = 1.22f,
                GrapplePower = 1.20f,
                Gear = GearStyle.BrawlerMohawk,
                PrimaryColor = new Color(1f, 0.18f, 0.33f, 1f),
                SecondaryColor = new Color(1f, 0.48f, 0f, 1f),
                SkinTone = new Color(0.88f, 0.69f, 0.56f, 1f),
                SpeedStat = 64,
                PowerStat = 98,
                TechStat = 72
            },
            new SuperstarProfile
            {
                Id = "viper",
                Name = "VIPER VALKYRIE",
                Moniker = "STRIKE SPECIALIST",
                StyleTag = "TECHNICIAN",
                FinisherName = "APEX VIPER DRIVER",
                MaxHp = 115f,
                MoveSpeed = 5.1f,
                StrikePower = 1.12f,
                GrapplePower = 1.12f,
                Gear = GearStyle.ViperCrest,
                PrimaryColor = new Color(0f, 0.90f, 0.46f, 1f),
                SecondaryColor = new Color(1f, 0.72f, 0f, 1f),
                SkinTone = new Color(0.91f, 0.73f, 0.60f, 1f),
                SpeedStat = 88,
                PowerStat = 84,
                TechStat = 96
            }
        };
    }

    public class FighterState
    {
        public bool IsPlayer;
        public SuperstarProfile Profile;
        public float X;
        public float Y;
        public float Z;
        public float Vx;
        public float Vy;
        public float Vz;
        public bool FacingRight;
        public float Hp;
        public float TrailingHp;
        public float Momentum;
        public FighterAction Action = FighterAction.Idle;
        public float ActionTimer;
        public float ActionDuration;
        public bool HitApplied;
        public int ComboStep;
        public float ComboResetTimer;
        public float KnockdownTimer;
        public float HitFlashTimer;
        public float WalkPhase;

        public float HpRatio => Profile != null && Profile.MaxHp > 0f ? Mathf.Clamp01(Hp / Profile.MaxHp) : 0f;
        public float TrailingHpRatio => Profile != null && Profile.MaxHp > 0f ? Mathf.Clamp01(TrailingHp / Profile.MaxHp) : 0f;
        public bool IsFinisherReady => Momentum >= 100f;
        public bool IsKnockedDown => Action == FighterAction.KnockedDown;
        public bool IsPinVulnerable => HpRatio <= 0.35f;
        public bool IsBusy =>
            Action == FighterAction.Punch ||
            Action == FighterAction.Kick ||
            Action == FighterAction.GrappleSlam ||
            Action == FighterAction.Finisher ||
            Action == FighterAction.HitStun ||
            Action == FighterAction.KnockedDown ||
            Action == FighterAction.Pinning ||
            Action == FighterAction.Pinned ||
            Action == FighterAction.KickoutBurst ||
            Action == FighterAction.Victory ||
            Action == FighterAction.Defeated;
    }

    public struct MatchTelemetry
    {
        public float ElapsedSeconds;
        public int StrikesLanded;
        public int GrapplesLanded;
        public int CurrentCombo;
        public int MaxCombo;
        public int PlayerDamageDealt;
        public int AiDamageDealt;
        public int NearFalls;
    }

    public enum MatchSqlFilter
    {
        All = 0,
        Wins = 1,
        Losses = 2
    }

    [Serializable]
    public class SqlCareerProfileRecord
    {
        public string userId = "local_contender";
        public string displayName = "Contender";
        public string favoriteSuperstarId = "apex";
        public int matchesPlayed;
        public int wins;
        public int losses;
        public int pinfallWins;
        public int knockoutWins;
        public int bestCombo;
        public int totalDamageDealt;
        public int currentWinStreak;
        public int bestWinStreak;
        public bool syncedToFirebase;
        public long updatedAtUnixMs;
    }

    [Serializable]
    public class SqlMatchRecord
    {
        public string id = "";
        public string userId = "local_contender";
        public string playerName = "";
        public string opponentName = "";
        public string difficulty = "CONTENDER";
        public bool playerWon;
        public string winMethod = "3-COUNT PINFALL";
        public int durationSeconds;
        public int playerDamageDealt;
        public int aiDamageDealt;
        public int maxCombo;
        public int nearFalls;
        public bool syncedToFirebase;
        public long createdAtUnixMs;
    }

    [Serializable]
    public class SqlDatabaseSnapshot
    {
        public SqlCareerProfileRecord[] profiles = Array.Empty<SqlCareerProfileRecord>();
        public SqlMatchRecord[] matches = Array.Empty<SqlMatchRecord>();
    }
}
