using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    /// <summary>
    /// Animates multi-part modular 3D Characters & Zombies (Torso, Head, Arm_L, Arm_R, Leg_L, Leg_R)
    /// imported from Assets/Models/Characters/ and Assets/Models/Zombies/.
    /// Also drives optional Unity Animator parameters if a Mixamo/Humanoid AnimatorController is attached.
    /// </summary>
    public class ProceduralRigAnimator : MonoBehaviour
    {
        public bool isZombie;
        public float walkSpeed = 7.5f;
        public Animator optionalUnityAnimator;

        private Transform _torso, _head, _armL, _armR, _legL, _legR;
        private Vector3 _torsoBasePos;
        private Quaternion _armLBase, _armRBase, _legLBase, _legRBase, _headBase;
        private float _phase;
        private float _recoil;
        private bool _isDead;
        private float _deathProgress;
        private float _attackPulse;

        private void Awake()
        {
            _torso = FindDeep(transform, "Torso");
            _head = FindDeep(transform, "Head");
            _armL = FindDeep(transform, "Arm_L");
            _armR = FindDeep(transform, "Arm_R");
            _legL = FindDeep(transform, "Leg_L");
            _legR = FindDeep(transform, "Leg_R");
            if (_torso != null) _torsoBasePos = _torso.localPosition;
            if (_armL != null) _armLBase = _armL.localRotation;
            if (_armR != null) _armRBase = _armR.localRotation;
            if (_legL != null) _legLBase = _legL.localRotation;
            if (_legR != null) _legRBase = _legR.localRotation;
            if (_head != null) _headBase = _head.localRotation;
        }

        public void TriggerFireRecoil() => _recoil = 1f;
        public void TriggerAttack() => _attackPulse = 1f;
        public void TriggerDeath() => _isDead = true;

        public void UpdateMotion(float normalizedSpeed, bool isAiming, bool isCrouching)
        {
            float dt = Time.deltaTime;
            if (optionalUnityAnimator != null && optionalUnityAnimator.runtimeAnimatorController != null)
            {
                optionalUnityAnimator.SetFloat("Speed", normalizedSpeed);
                optionalUnityAnimator.SetBool("IsAiming", isAiming);
                optionalUnityAnimator.SetBool("IsDead", _isDead);
            }

            if (_isDead)
            {
                _deathProgress = Mathf.Clamp01(_deathProgress + dt * 2.2f);
                transform.localRotation = Quaternion.Slerp(transform.localRotation, Quaternion.Euler(-88f, transform.localEulerAngles.y, 0f), dt * 6f);
                return;
            }

            _recoil = Mathf.MoveTowards(_recoil, 0f, dt * 7f);
            _attackPulse = Mathf.MoveTowards(_attackPulse, 0f, dt * 4f);
            float moveAmp = Mathf.Clamp01(normalizedSpeed);
            _phase += dt * (moveAmp > 0.05f ? walkSpeed * (0.5f + moveAmp * 0.8f) : 1.6f);

            float swing = Mathf.Sin(_phase) * 28f * moveAmp;
            float bob = Mathf.Abs(Mathf.Sin(_phase)) * 0.055f * moveAmp;
            float crouchOffset = isCrouching ? -0.32f : 0f;

            if (_torso != null) _torso.localPosition = _torsoBasePos + new Vector3(0f, bob + crouchOffset, 0f);
            if (_legL != null) _legL.localRotation = _legLBase * Quaternion.Euler(swing, 0f, 0f);
            if (_legR != null) _legR.localRotation = _legRBase * Quaternion.Euler(-swing, 0f, 0f);

            if (isZombie)
            {
                float lunge = Mathf.Sin(_attackPulse * Mathf.PI) * 38f;
                if (_armL != null) _armL.localRotation = _armLBase * Quaternion.Euler(-18f - lunge + swing * 0.35f, 0f, 0f);
                if (_armR != null) _armR.localRotation = _armRBase * Quaternion.Euler(-18f - lunge - swing * 0.35f, 0f, 0f);
                if (_head != null) _head.localRotation = _headBase * Quaternion.Euler(Mathf.Sin(_phase * 0.5f) * 6f, 0f, Mathf.Sin(_phase) * 5f);
            }
            else
            {
                float aimPitch = isAiming ? -18f : -6f;
                float kick = _recoil * 16f;
                if (_armR != null) _armR.localRotation = _armRBase * Quaternion.Euler(aimPitch - kick, 0f, 0f);
                if (_armL != null) _armL.localRotation = _armLBase * Quaternion.Euler(isAiming ? -15f : -swing * 0.65f, 0f, 0f);
                if (_head != null) _head.localRotation = _headBase * Quaternion.Euler(Mathf.Sin(_phase * 0.5f) * 2.5f, 0f, 0f);
            }
        }

        private static Transform FindDeep(Transform parent, string targetName)
        {
            foreach (Transform child in parent)
            {
                if (child.name == targetName) return child;
                var found = FindDeep(child, targetName);
                if (found != null) return found;
            }
            return null;
        }
    }
}
