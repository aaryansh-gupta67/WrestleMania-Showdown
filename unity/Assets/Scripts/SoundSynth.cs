using UnityEngine;

namespace WrestleManiaShowdown
{
    public enum SoundCue
    {
        Bell,
        Punch,
        Kick,
        Slam,
        Finisher,
        PinCount,
        Kickout,
        Victory
    }

    public class SoundSynth
    {
        private readonly AudioSource _source;
        private readonly AudioClip _bell;
        private readonly AudioClip _punch;
        private readonly AudioClip _kick;
        private readonly AudioClip _slam;
        private readonly AudioClip _finisher;
        private readonly AudioClip _pinCount;
        private readonly AudioClip _kickout;
        private readonly AudioClip _victory;

        public bool IsMuted { get; set; }

        public SoundSynth(GameObject host)
        {
            _source = host.AddComponent<AudioSource>();
            _source.playOnAwake = false;
            _source.spatialBlend = 0f;

            _bell = BuildTone("sfx_bell", 880f, 660f, 0.55f, 0.35f, false);
            _punch = BuildTone("sfx_punch", 220f, 75f, 0.11f, 0.45f, true);
            _kick = BuildTone("sfx_kick", 320f, 95f, 0.16f, 0.45f, true);
            _slam = BuildTone("sfx_slam", 140f, 45f, 0.28f, 0.55f, true);
            _finisher = BuildTone("sfx_finisher", 540f, 110f, 0.45f, 0.55f, true);
            _pinCount = BuildTone("sfx_pin", 520f, 440f, 0.12f, 0.35f, false);
            _kickout = BuildTone("sfx_kickout", 360f, 760f, 0.24f, 0.42f, false);
            _victory = BuildChord("sfx_victory");
        }

        public void Play(SoundCue cue)
        {
            if (IsMuted || _source == null) return;
            AudioClip clip = cue switch
            {
                SoundCue.Bell => _bell,
                SoundCue.Punch => _punch,
                SoundCue.Kick => _kick,
                SoundCue.Slam => _slam,
                SoundCue.Finisher => _finisher,
                SoundCue.PinCount => _pinCount,
                SoundCue.Kickout => _kickout,
                SoundCue.Victory => _victory,
                _ => null
            };
            if (clip != null) _source.PlayOneShot(clip);
        }

        private static AudioClip BuildTone(string name, float startFreq, float endFreq, float duration, float gain, bool noiseBurst)
        {
            const int sampleRate = 22050;
            int count = Mathf.Max(256, Mathf.RoundToInt(sampleRate * duration));
            float[] data = new float[count];
            float phase = 0f;
            var rng = new System.Random(name.GetHashCode());

            for (int i = 0; i < count; i++)
            {
                float t = (float)i / count;
                float freq = Mathf.Lerp(startFreq, endFreq, t);
                phase += (2f * Mathf.PI * freq) / sampleRate;
                float env = Mathf.Pow(1f - t, 1.5f);
                float sample = Mathf.Sin(phase);
                if (noiseBurst)
                {
                    float noise = (float)(rng.NextDouble() * 2.0 - 1.0);
                    sample = sample * 0.65f + noise * 0.35f * (1f - t);
                }
                data[i] = Mathf.Clamp(sample * env * gain, -1f, 1f);
            }

            AudioClip clip = AudioClip.Create(name, count, 1, sampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }

        private static AudioClip BuildChord(string name)
        {
            const int sampleRate = 22050;
            float duration = 0.65f;
            int count = Mathf.RoundToInt(sampleRate * duration);
            float[] data = new float[count];
            float[] freqs = { 440f, 554.37f, 659.25f };
            for (int i = 0; i < count; i++)
            {
                float t = (float)i / count;
                float sec = (float)i / sampleRate;
                float env = Mathf.Pow(1f - t, 1.2f);
                float sum = 0f;
                for (int f = 0; f < freqs.Length; f++)
                {
                    sum += Mathf.Sin(2f * Mathf.PI * freqs[f] * sec);
                }
                data[i] = Mathf.Clamp((sum / freqs.Length) * env * 0.4f, -1f, 1f);
            }
            AudioClip clip = AudioClip.Create(name, count, 1, sampleRate, false);
            clip.SetData(data, 0);
            return clip;
        }
    }
}
