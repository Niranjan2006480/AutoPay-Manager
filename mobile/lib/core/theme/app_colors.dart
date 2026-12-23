import 'package:flutter/material.dart';

/// Exact Royal Purple & Soft Lavender design tokens extracted from frontend/src/styles/app.css.
class AppColors {
  AppColors._();

  // Brand tokens
  static const Color brandPrimary = Color(0xFF33205E);      // Royal Purple
  static const Color brandPrimaryDeep = Color(0xFF241546);  // Deep Royal Purple
  static const Color brandPrimaryMid = Color(0xFF4A3185);   // Mid Royal Purple
  static const Color brandAccent = Color(0xFF7651C9);       // Vibrant Purple
  static const Color brandAccentHover = Color(0xFF6440B8);  // Hover Vibrant Purple
  static const Color brandAccentSoft = Color(0xFFEDE7FA);   // Subtle Lavender Tint

  // Backgrounds & surfaces
  static const Color bgPage = Color(0xFFF2EFFB);            // Soft Lavender
  static const Color bgLavenderMist = Color(0xFFDCD2F5);    // Lavender Mist
  static const Color surfaceWhite = Color(0xFFFFFFFF);
  static const Color surfaceSubtle = Color(0xFFF7F5FC);

  // Typography colors
  static const Color textPrimary = Color(0xFF33205E);
  static const Color textSecondary = Color(0xFF655C75);
  static const Color textOnDark = Color(0xFFFFFFFF);
  static const Color textOnDarkMuted = Color(0xE0DCD2F5);

  // Borders
  static const Color border = Color(0xFFE8E2F2);
  static const Color borderStrong = Color(0xFFD4C9E8);

  // Semantic colors
  static const Color success = Color(0xFF21865A);
  static const Color successBg = Color(0x1C21865A);
  static const Color successBorder = Color(0x3D21865A);
  static const Color successText = Color(0xFF176643);

  static const Color warning = Color(0xFFD99035);
  static const Color warningBg = Color(0x24D99035);
  static const Color warningBorder = Color(0x47D99035);
  static const Color warningText = Color(0xFF8F560E);

  static const Color error = Color(0xFFDC5555);
  static const Color errorBg = Color(0x1CDC5555);
  static const Color errorBorder = Color(0x47DC5555);
  static const Color errorText = Color(0xFFA52D2D);

  static const Color info = Color(0xFF7651C9);
  static const Color infoBg = Color(0x1C7651C9);
  static const Color infoBorder = Color(0x3D7651C9);
  static const Color infoText = Color(0xFF4C2E94);

  // Hero gradients matching web app
  static const LinearGradient heroGradient = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [brandPrimary, brandPrimaryMid, brandAccent],
  );

  static const LinearGradient cardPreviewGradient = LinearGradient(
    begin: Alignment.topLeft,
    end: Alignment.bottomRight,
    colors: [brandPrimaryDeep, brandPrimary, brandPrimaryMid],
  );
}
