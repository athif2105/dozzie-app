package com.athif.dozzie

import androidx.compose.ui.geometry.Offset

/**
 * All fixed data from koala_rig_v3.svg.
 * No logic here — just constants the Canvas drawing code reads.
 *
 * Coordinate system: SVG viewBox 0 0 512 512.
 * KoalaCanvas scales the DrawScope so these raw numbers work directly.
 */
object KoalaRig {

    /** The SVG viewBox size. KoalaCanvas scales to fit this into the composable. */
    const val VIEWBOX = 512f

    // ── Pivot points ──────────────────────────────────────────────────────────
    // These are the rotation/scale centres used in the HTML prototype CSS.
    // Stored here so animation code can reference them by name.
    val PIVOT_BODY    = Offset(256f, 452f)   // body breathes, scales from feet
    val PIVOT_HEAD    = Offset(256f, 310f)   // head tilts at neck base
    val PIVOT_EAR_L   = Offset(150f, 215f)
    val PIVOT_EAR_R   = Offset(362f, 215f)
    val PIVOT_CHEEK_L = Offset(182f, 254f)
    val PIVOT_CHEEK_R = Offset(330f, 254f)
    val PIVOT_EYE_L   = Offset(202f, 216f)
    val PIVOT_EYE_R   = Offset(310f, 216f)
    val PIVOT_LID_L   = Offset(202f, 197f)   // lids close by scaling down from top edge
    val PIVOT_LID_R   = Offset(310f, 197f)
    val PIVOT_BROW_L  = Offset(202f, 194f)
    val PIVOT_BROW_R  = Offset(310f, 194f)
    val PIVOT_MOUTH   = Offset(256f, 278f)

    // ── SVG path data ─────────────────────────────────────────────────────────
    // Verbatim 'd' attributes from the SVG. PathParser turns these into Path objects.
    const val PATH_TORSO       = "M 160 320 C 150 240 362 240 352 320 C 378 335 402 372 388 412 C 376 452 330 452 256 452 C 182 452 136 452 124 412 C 110 372 134 335 160 320 Z"
    const val PATH_BELLY       = "M 216 280 Q 256 265 296 280 C 316 330 310 395 256 405 C 202 395 196 330 216 280 Z"
    const val PATH_NOSE        = "M 234 200 C 234 186 278 186 278 200 C 285 240 282 266 256 266 C 230 266 227 240 234 200 Z"
    const val PATH_BROW_L      = "M 188 190 Q 202 185 216 190"
    const val PATH_BROW_R      = "M 296 190 Q 310 185 324 190"
    const val PATH_CLOSED_L    = "M 188 214 Q 202 224 216 214"
    const val PATH_CLOSED_R    = "M 296 214 Q 310 224 324 214"
    const val PATH_HAPPY_L     = "M 188 220 Q 202 204 216 220"
    const val PATH_HAPPY_R     = "M 296 220 Q 310 204 324 220"
    const val PATH_MOUTH_SMILE = "M 244 280 Q 256 290 268 280"
    const val PATH_MOUTH_FROWN = "M 244 292 Q 256 280 268 292"
    const val PATH_MOUTH_OPEN  = "M 232 278 Q 256 270 280 278 Q 282 322 256 322 Q 230 322 232 278 Z"

    // ── Ellipse / circle params (cx, cy, rx, ry or r) ─────────────────────────
    // DrawScope.drawOval needs topLeft + size. See the oval() helper in KoalaCanvas.
    const val NECK_CX = 256f;  const val NECK_CY = 305f;  const val NECK_RX = 92f;  const val NECK_RY = 45f
    const val HEAD_CX = 256f;  const val HEAD_CY = 225f;  const val HEAD_RX = 124f; const val HEAD_RY = 108f

    const val CHEEK_L_CX = 182f; const val CHEEK_L_CY = 254f; const val CHEEK_L_RX = 26f; const val CHEEK_L_RY = 17f
    const val CHEEK_R_CX = 330f; const val CHEEK_R_CY = 254f; const val CHEEK_R_RX = 26f; const val CHEEK_R_RY = 17f

    const val EYE_L_CX = 202f; const val EYE_L_CY = 216f; const val EYE_L_RX = 14f; const val EYE_L_RY = 16f
    const val EYE_R_CX = 310f; const val EYE_R_CY = 216f; const val EYE_R_RX = 14f; const val EYE_R_RY = 16f

    const val LID_L_CX = 202f; const val LID_L_CY = 216f; const val LID_L_RX = 17f; const val LID_L_RY = 19f
    const val LID_R_CX = 310f; const val LID_R_CY = 216f; const val LID_R_RX = 17f; const val LID_R_RY = 19f

    const val FOOT_L_CX = 168f; const val FOOT_L_CY = 418f
    const val FOOT_R_CX = 344f; const val FOOT_R_CY = 418f

    const val NOSE_HL_CX = 256f; const val NOSE_HL_CY = 208f; const val NOSE_HL_RX = 10f; const val NOSE_HL_RY = 7f
    const val TONGUE_CX  = 256f; const val TONGUE_CY  = 312f; const val TONGUE_RX  = 13f; const val TONGUE_RY  = 8f

    // ── Leaf prop ──────────────────────────────────────────────────────────────
    // The leaf is drawn centered at (0,0) then positioned with withTransform.
    // It's a simple elongated oval with pointed ends — a eucalyptus leaf shape.
    const val PATH_LEAF      = "M 0 -28 C 14 -20 16 0 0 28 C -16 0 -14 -20 0 -28 Z"
    const val PATH_LEAF_VEIN = "M 0 -22 L 0 22"   // centre vein, drawn as a stroke

    // Where the leaf sits before eating (near the right arm)
    const val LEAF_REST_X     = 298f
    const val LEAF_REST_Y     = 352f
    const val LEAF_REST_ANGLE = -30f   // degrees

    // Where the leaf moves to when being eaten (in front of the mouth)
    const val LEAF_EAT_X     = 258f
    const val LEAF_EAT_Y     = 294f
    const val LEAF_EAT_ANGLE = 0f

    // Arm end-points when raised toward mouth (lerped from resting position)
    // Resting:  left=(222,346)  right=(290,346)
    // Raised:   left=(242,294)  right=(270,294)
    const val ARM_L_END_REST_X = 222f; const val ARM_L_END_REST_Y = 346f
    const val ARM_L_END_LIFT_X = 242f; const val ARM_L_END_LIFT_Y = 294f
    const val ARM_R_END_REST_X = 290f; const val ARM_R_END_REST_Y = 346f
    const val ARM_R_END_LIFT_X = 270f; const val ARM_R_END_LIFT_Y = 294f

}
