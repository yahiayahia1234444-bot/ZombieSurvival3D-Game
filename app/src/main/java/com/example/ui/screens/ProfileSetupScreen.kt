package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.CharacterPreviewSurface
import com.example.engine.PreviewAnimState
import com.example.game.model.AgeGroup
import com.example.game.model.AppLanguage
import com.example.game.model.CharacterPreset
import com.example.game.model.PlayerProfile
import com.example.game.model.WeaponId
import com.example.ui.components.SafeOutlinedTextField
import com.example.ui.theme.EmeraldBio
import com.example.ui.theme.HazardAmber
import com.example.ui.theme.ObsidianNight

/**
 * First-time survivor profile setup screen (shown ONLY for brand-new accounts).
 * Returning accounts skip straight to Home with their full cloud inventory restored.
 * Age group is stored strictly privately and is never broadcast to other players.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileSetupScreen(
    profile: PlayerProfile,
    language: AppLanguage,
    onCompleteSetup: (nickname: String, ageGroup: AgeGroup, character: CharacterPreset) -> Unit
) {
    val isAr = language == AppLanguage.AR
    val isFr = language == AppLanguage.FR
    fun t(ar: String, en: String, fr: String): String = when (language) {
        AppLanguage.AR -> ar
        AppLanguage.FR -> fr
        AppLanguage.EN -> en
    }

    var nickname by remember(profile.userId) {
        mutableStateOf(
            profile.displayName.takeIf { it.isNotBlank() && it != "Survivor" }.orEmpty()
        )
    }
    var selectedAge by remember { mutableStateOf(profile.ageGroupEnum() ?: AgeGroup.ADULT_18_PLUS) }
    var selectedCharacter by remember { mutableStateOf(profile.characterPreset()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1214), ObsidianNight, Color(0xFF080D0F))
                )
            )
            .displayCutoutPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Live 3D Character Preview holding starter weapon
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF10191C),
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .border(1.dp, EmeraldBio.copy(alpha = 0.38f), RoundedCornerShape(20.dp))
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CharacterPreviewSurface(
                        characterPreset = selectedCharacter,
                        equippedWeapon = WeaponId.RED9,
                        zombieType = null,
                        animState = PreviewAnimState.AIM,
                        modifier = Modifier.fillMaxSize(),
                        backpackTier = com.example.game.model.BackpackTier.STARTER
                    )
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                text = selectedCharacter.label(language),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = selectedCharacter.role(language),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBio
                            )
                        }
                    }
                    Surface(
                        color = ObsidianNight.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "ID: ${profile.playerId.ifBlank { profile.userId.take(8) }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = HazardAmber,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Right: Nickname + Private Age Bracket + Character Picker + Create
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF111A1E).copy(alpha = 0.94f),
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight()
                    .border(1.dp, EmeraldBio.copy(alpha = 0.32f), RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Badge, contentDescription = null, tint = EmeraldBio)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = t(
                                "إنشاء ملف اللاعب الجديد",
                                "Create Survivor Profile",
                                "Créer votre profil de survivant"
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = t(
                            "هذه الشاشة تظهر مرة واحدة فقط للحساب الجديد. إذا سجّلت الدخول بحساب قديم سيُسترجع ملفك ومشترياتك تلقائياً.",
                            "Shown once for new accounts only. Existing accounts automatically restore all purchases and progress.",
                            "Affiché une seule fois pour les nouveaux comptes. Les comptes existants restaurent automatiquement tout leur progrès."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SafeOutlinedTextField(
                        value = nickname,
                        onValueChange = {
                            nickname = it
                            errorMsg = null
                        },
                        maxLength = 24,
                        singleLine = true,
                        label = {
                            Text(t("اسم اللاعب (Nickname)", "Player Nickname", "Pseudo du joueur"))
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null)
                        },
                        isError = errorMsg != null,
                        supportingText = {
                            if (errorMsg != null) Text(errorMsg.orEmpty())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_setup_nickname_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = HazardAmber, modifier = Modifier.size(16.dp))
                        Text(
                            text = t(
                                "الفئة العمرية (خاصة — لا تظهر للاعبين الآخرين أبداً)",
                                "Age Group (Private — never shown to other players)",
                                "Tranche d'âge (Privé — jamais visible aux autres)"
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = HazardAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AgeGroup.entries.forEach { group ->
                            FilterChip(
                                selected = selectedAge == group,
                                onClick = { selectedAge = group },
                                label = { Text(group.label(language)) },
                                modifier = Modifier.testTag("age_group_${group.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = t("اختر شخصيتك الأساسية", "Choose Your Character", "Choisissez votre personnage"),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CharacterPreset.entries) { preset ->
                            val isSel = preset == selectedCharacter
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSel) EmeraldBio.copy(alpha = 0.22f) else Color(0xFF1A252A))
                                    .border(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) EmeraldBio else Color(0xFF2D3E45),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedCharacter = preset }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("setup_char_${preset.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(preset.outfitColorHex))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = preset.label(language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = {
                            val trimmed = nickname.trim()
                            if (trimmed.length < 2) {
                                errorMsg = t(
                                    "اكتب اسماً من حرفين على الأقل",
                                    "Enter at least 2 characters",
                                    "Entrez au moins 2 caractères"
                                )
                                return@Button
                            }
                            onCompleteSetup(trimmed, selectedAge, selectedCharacter)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBio,
                            contentColor = ObsidianNight
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("profile_setup_confirm_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = t(
                                "حفظ الملف ودخول اللعبة",
                                "Save Profile & Enter Game",
                                "Enregistrer et entrer"
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (!isAr && !isFr) {
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }
            }
        }
    }
}
