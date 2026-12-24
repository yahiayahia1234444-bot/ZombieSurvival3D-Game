using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    public class DayNightWeatherController : MonoBehaviour
    {
        public Light directionalSun;
        [Range(0f, 24f)] public float timeOfDayHours = 12f;
        public float cycleSpeedHoursPerSecond = 0.02f;
        public ParticleSystem activeWeatherParticles;

        private void Update()
        {
            timeOfDayHours = (timeOfDayHours + Time.deltaTime * cycleSpeedHoursPerSecond) % 24f;
            if (directionalSun != null)
            {
                float angle = (timeOfDayHours / 24f) * 360f - 90f;
                directionalSun.transform.rotation = Quaternion.Euler(angle, 170f, 0f);
                directionalSun.intensity = Mathf.Lerp(0.25f, 1.35f, Mathf.Clamp01(Mathf.Sin(timeOfDayHours / 24f * Mathf.PI)));
            }
        }
    }
}
