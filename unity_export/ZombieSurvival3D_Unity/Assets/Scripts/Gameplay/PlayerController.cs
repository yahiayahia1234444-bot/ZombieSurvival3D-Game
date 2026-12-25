using UnityEngine;

namespace ZombieSurvival3D.Gameplay
{
    [RequireComponent(typeof(CharacterController))]
    public class PlayerController : MonoBehaviour
    {
        public float moveSpeed = 6.4f;
        public float sprintMultiplier = 1.42f;
        public float crouchMultiplier = 0.55f;
        public float jumpHeight = 1.4f;
        public float maxHp = 100f;
        public float currentHp = 100f;
        public bool isCrouching;
        public bool isAiming;
        public bool isSprinting;
        public bool isMoving;

        public ProceduralRigAnimator rigAnimator;
        public WeaponController weaponController;
        public SurvivalStatsSystem survivalStats;

        private CharacterController _cc;
        private Vector3 _velocity;

        private void Awake()
        {
            _cc = GetComponent<CharacterController>();
            if (rigAnimator == null) rigAnimator = GetComponent<ProceduralRigAnimator>();
            if (weaponController == null) weaponController = GetComponent<WeaponController>();
            if (survivalStats == null) survivalStats = FindObjectOfType<SurvivalStatsSystem>();
        }

        private void Update()
        {
            float h = Mathf.Clamp(Input.GetAxis("Horizontal") + MobileInputState.MoveAxis.x, -1f, 1f);
            float v = Mathf.Clamp(Input.GetAxis("Vertical") + MobileInputState.MoveAxis.y, -1f, 1f);

            if (Input.GetKeyDown(KeyCode.C) || MobileInputState.CrouchToggleQueued)
            {
                isCrouching = !isCrouching;
                MobileInputState.CrouchToggleQueued = false;
            }
            isAiming = Input.GetMouseButton(1) || MobileInputState.Aiming;

            bool wantsSprint = Input.GetKey(KeyCode.LeftShift) || MobileInputState.Sprinting;
            bool canSprint = survivalStats == null || survivalStats.CanSprint();
            isSprinting = wantsSprint && canSprint && !isCrouching;

            float mult = isCrouching ? crouchMultiplier : (isSprinting ? sprintMultiplier : 1f);
            Vector3 move = (transform.right * h + transform.forward * v);
            if (move.sqrMagnitude > 1f) move.Normalize();
            isMoving = move.sqrMagnitude > 0.01f;
            _cc.Move(move * (moveSpeed * mult * Time.deltaTime));

            if (_cc.isGrounded && _velocity.y < 0f) _velocity.y = -2f;
            if (_cc.isGrounded && (Input.GetButtonDown("Jump") || MobileInputState.JumpQueued))
            {
                _velocity.y = Mathf.Sqrt(jumpHeight * -2f * Physics.gravity.y);
                MobileInputState.JumpQueued = false;
            }
            _velocity.y += Physics.gravity.y * Time.deltaTime;
            _cc.Move(_velocity * Time.deltaTime);

            if (MobileInputState.MedkitQueued)
            {
                MobileInputState.MedkitQueued = false;
                if (survivalStats != null) survivalStats.UseMedkit();
            }

            if (rigAnimator != null) rigAnimator.UpdateMotion(move.magnitude * mult, isAiming, isCrouching);
        }

        public void Heal(float amount)
        {
            if (currentHp <= 0f) return;
            currentHp = Mathf.Min(maxHp, currentHp + Mathf.Max(0f, amount));
        }

        public void ApplyDamage(float dmg)
        {
            currentHp = Mathf.Max(0f, currentHp - Mathf.Max(0f, dmg));
            if (currentHp <= 0f && rigAnimator != null) rigAnimator.TriggerDeath();
        }
    }
}
