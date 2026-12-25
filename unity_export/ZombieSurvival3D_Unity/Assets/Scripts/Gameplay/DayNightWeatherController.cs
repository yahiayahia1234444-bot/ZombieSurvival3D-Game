using UnityEngine;
using ZombieSurvival3D.Core;

namespace ZombieSurvival3D.Gameplay
{
    public class DayNightWeatherController : MonoBehaviour
    {
        public Light directionalSun;
        [Range(0f, 24f)] public float timeOfDayHours = 12f;
        public float cycleSpeedHoursPerSecond = 0.02f;
        public WeatherKind activeWeather = WeatherKind.Clear;
        public ParticleSystem activeWeatherParticles;

        public void ApplyWeather(WeatherKind kind)
        {
            activeWeather = kind;
            RenderSettings.fog = true;
            RenderSettings.fogMode = FogMode.ExponentialSquared;

            switch (kind)
            {
                case WeatherKind.Rain:
                    RenderSettings.fogDensity = 0.016f;
                    RenderSettings.fogColor = new Color(0.45f, 0.50f, 0.56f);
                    break;
                case WeatherKind.Snow:
                    RenderSettings.fogDensity = 0.018f;
                    RenderSettings.fogColor = new Color(0.76f, 0.82f, 0.88f);
                    break;
                case WeatherKind.Sandstorm:
                    RenderSettings.fogDensity = 0.024f;
                    RenderSettings.fogColor = new Color(0.76f, 0.58f, 0.36f);
                    break;
                case WeatherKind.Fog:
                    RenderSettings.fogDensity = 0.026f;
                    RenderSettings.fogColor = new Color(0.55f, 0.58f, 0.60f);
                    break;
                case WeatherKind.Spores:
                    RenderSettings.fogDensity = 0.020f;
                    RenderSettings.fogColor = new Color(0.32f, 0.44f, 0.32f);
                    break;
                case WeatherKind.Ash:
                    RenderSettings.fogDensity = 0.019f;
                    RenderSettings.fogColor = new Color(0.38f, 0.35f, 0.34f);
                    break;
                default:
                    RenderSettings.fogDensity = 0.008f;
                    RenderSettings.fogColor = new Color(0.62f, 0.68f, 0.74f);
                    break;
            }

            if (activeWeatherParticles != null)
            {
                var em = activeWeatherParticles.emission;
                em.enabled = (kind != WeatherKind.Clear);
                if (kind != WeatherKind.Clear && !activeWeatherParticles.isPlaying)
                    activeWeatherParticles.Play();
            }
        }

        private void Update()
        {
            timeOfDayHours = (timeOfDayHours + Time.deltaTime * cycleSpeedHoursPerSecond) % 24f;
            if (directionalSun != null)
            {
                float angle = (timeOfDayHours / 24f) * 360f - 90f;
                directionalSun.transform.rotation = Quaternion.Euler(angle, 170f, 0f);
                float daylight = Mathf.Clamp01(Mathf.Sin(timeOfDayHours / 24f * Mathf.PI));
                float weatherDim = activeWeather == WeatherKind.Clear ? 1f : 0.72f;
                directionalSun.intensity = Mathf.Lerp(0.25f, 1.35f, daylight) * weatherDim;
                RenderSettings.ambientIntensity = Mathf.Lerp(0.38f, 1.0f, daylight);
            }
        }
    }
}
