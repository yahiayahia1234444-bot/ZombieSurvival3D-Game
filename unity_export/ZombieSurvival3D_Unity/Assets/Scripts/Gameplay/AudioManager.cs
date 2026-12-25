using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    public class AudioManager : MonoBehaviour
    {
        public AudioSource sfxSource;
        public AudioClip gunshotClip;
        public AudioClip reloadClip;
        public AudioClip crateOpenClip;
        public AudioClip zombieGrowlClip;

        public void PlayGunshot() { if (sfxSource != null && gunshotClip != null) sfxSource.PlayOneShot(gunshotClip); }
        public void PlayReload() { if (sfxSource != null && reloadClip != null) sfxSource.PlayOneShot(reloadClip); }
        public void PlayCrateOpen() { if (sfxSource != null && crateOpenClip != null) sfxSource.PlayOneShot(crateOpenClip); }
        public void PlayZombieGrowl() { if (sfxSource != null && zombieGrowlClip != null) sfxSource.PlayOneShot(zombieGrowlClip); }
    }
}
