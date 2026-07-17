package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// --- Organic Light Green Theme Colors ---
val OrganicBg = Color(0xFFF1F6F1)               // Very soft minty-sage clean background
val OrganicOnBg = Color(0xFF112212)             // Deep charcoal green for body text
val OrganicPrimary = Color(0xFF2E7D32)          // Rich organic forest green
val OrganicOnPrimary = Color(0xFFFFFFFF)        // High contrast white for text on primary
val OrganicCardBg = Color(0xFFFFFFFF)           // Crisp white for section containers
val OrganicCardItemBg = Color(0xFFE8F5E9)       // Soft pale green tint for nested items/cards
val OrganicBorder = Color(0xFFC8E6C9)           // Pastel mint-sage color for borders & dividers
val OrganicTextMuted = Color(0xFF558B2F)        // Pleasant olive-sage text
val OrganicTextSecondary = Color(0xFF455A64)    // Slate grey-green for descriptions

// --- Map Veg variables to the new Organic Light Green theme ---
val VegBg = OrganicBg                          // Screen background
val VegGreenDark = OrganicPrimary              // Primary headers & major accents
val VegGreenMid = Color(0xFF4CAF50)            // Vibrant green for success/profits
val VegGreenLight = OrganicBorder              // Subtle sage green borders
val VegOrange = Color(0xFFF57C00)              // Saturated warm orange for highlighted actions/CTA
val VegCardBg = OrganicCardBg                  // Crisp white card background

// Backward compatibility mappings to ensure existing references compile and apply the light theme perfectly
val ElegantBg = OrganicBg
val ElegantOnBg = OrganicOnBg
val ElegantPrimary = OrganicPrimary
val ElegantOnPrimary = OrganicOnPrimary
val ElegantCardBg = OrganicCardBg
val ElegantCardItemBg = OrganicCardItemBg
val ElegantBorder = OrganicBorder
val ElegantTextMuted = OrganicTextMuted
val ElegantTextSecondary = OrganicTextSecondary
