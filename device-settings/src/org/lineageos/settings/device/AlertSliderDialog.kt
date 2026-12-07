/*
 * SPDX-FileCopyrightText: 2019 CypherOS
 * SPDX-FileCopyrightText: 2014-2020 Paranoid Android
 * SPDX-FileCopyrightText: 2023-2026 The LineageOS Project
 * SPDX-FileCopyrightText: 2023 Yet Another AOSP Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.device

import android.animation.Animator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Dialog
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.TransitionDrawable
import android.view.Gravity
import android.view.Surface
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class AlertSliderDialog(private val context: Context, private val sysuiContext: Context) :
    Dialog(context, R.style.alert_slider_theme) {
    private val dialogView by lazy { findViewById<LinearLayout>(R.id.alert_slider_dialog)!! }
    private val frameView by lazy { findViewById<ViewGroup>(R.id.alert_slider_view)!! }
    private val iconView by lazy { findViewById<ImageView>(R.id.alert_slider_icon)!! }
    private val textView by lazy { findViewById<TextView>(R.id.alert_slider_text)!! }

    private val rotation: Int = context.display.rotation
    private val isLandscape = rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270
    private val flip = context.resources.getBoolean(R.bool.alert_slider_dialog_left)

    private val length: Int
    private val xPos: Int
    private val yPos: Int

    private var isAnimating = false
    private var animator = ValueAnimator()

    init {
        window?.let {
            it.requestFeature(Window.FEATURE_NO_TITLE)
            it.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            it.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            it.addFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
            )
            it.addPrivateFlags(WindowManager.LayoutParams.PRIVATE_FLAG_TRUSTED_OVERLAY)
            it.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
            it.setType(WindowManager.LayoutParams.TYPE_VOLUME_OVERLAY)
            it.attributes =
                it.attributes.apply {
                    format = PixelFormat.TRANSLUCENT
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    title = TAG
                }
        }

        setCanceledOnTouchOutside(false)
        setContentView(R.layout.alert_slider_dialog)

        val res = context.resources
        val fraction = res.getFraction(R.fraction.alert_slider_dialog_y, 1, 1)
        val widthPixels = res.displayMetrics.widthPixels
        val heightPixels = res.displayMetrics.heightPixels
        val pads = dialogView.paddingTop * 2
        length =
            if (isLandscape) res.getDimension(R.dimen.alert_slider_dialog_width).toInt()
            else res.getDimension(R.dimen.alert_slider_dialog_height).toInt()
        val hv = (length + pads) * 0.5

        xPos =
            if (isLandscape) (widthPixels * fraction - hv).toInt()
            else if (flip) 0 else widthPixels / 100
        yPos =
            if (isLandscape) (if (flip) (widthPixels / 100) else 0)
            else (heightPixels * fraction - hv).toInt()

        window?.let {
            it.attributes =
                it.attributes.apply {
                    gravity =
                        when (rotation) {
                            Surface.ROTATION_0 ->
                                if (flip) Gravity.TOP or Gravity.LEFT
                                else Gravity.TOP or Gravity.RIGHT
                            Surface.ROTATION_90 ->
                                if (flip) Gravity.BOTTOM or Gravity.LEFT
                                else Gravity.TOP or Gravity.LEFT
                            Surface.ROTATION_270 ->
                                if (flip) Gravity.TOP or Gravity.RIGHT
                                else Gravity.BOTTOM or Gravity.RIGHT
                            else ->
                                if (flip) Gravity.BOTTOM or Gravity.LEFT
                                else Gravity.TOP or Gravity.LEFT
                        }

                    x = xPos
                    y = yPos
                }
        }
    }

    @Synchronized
    fun setState(position: Int, mode: Int, packageName: String? = null) {
        val delta =
            length *
                when (position) {
                    POSITION_TOP -> -1
                    POSITION_BOTTOM -> 1
                    else -> 0
                }

        var endX = xPos
        var endY = yPos
        if (isLandscape) endX += delta else endY += delta

        if (isShowing) {
            animatePosition(endX, endY, position, mode, packageName)
        } else {
            applyUiMode(mode, packageName)
            applyPositionAndBackground(endX, endY, position)
        }
    }

    @Synchronized
    private fun animatePosition(
        endX: Int,
        endY: Int,
        position: Int,
        mode: Int,
        packageName: String?,
    ) {
        if (isAnimating) animator.cancel()
        animator = ValueAnimator()
        animator.duration = 100
        animator.interpolator = OvershootInterpolator()

        window?.let {
            animator.setValues(
                PropertyValuesHolder.ofInt("x", it.attributes.x, endX),
                PropertyValuesHolder.ofInt("y", it.attributes.y, endY),
            )
        }

        animator.addUpdateListener { animation ->
            window?.let {
                it.attributes =
                    it.attributes.apply {
                        x = animation.getAnimatedValue("x") as Int
                        y = animation.getAnimatedValue("y") as Int
                    }
            }
        }

        animator.addListener(
            object : Animator.AnimatorListener {
                override fun onAnimationStart(animation: Animator) {
                    isAnimating = true
                    applyUiMode(mode, packageName)
                    val transition =
                        TransitionDrawable(
                            arrayOf(
                                frameView.background,
                                context.resources.getDrawable(
                                    backgroundFor(rotation, position, flip),
                                    null,
                                ),
                            )
                        )
                    frameView.background = transition
                    transition.setCrossFadeEnabled(true)
                    transition.startTransition(30)
                }

                override fun onAnimationEnd(animation: Animator) {
                    applyPositionAndBackground(endX, endY, position)
                    isAnimating = false
                }

                override fun onAnimationCancel(animation: Animator) {}

                override fun onAnimationRepeat(animation: Animator) {}
            }
        )
        animator.start()
    }

    private fun applyUiTheme() {
        val currentUiMode = sysuiContext.resources.configuration.uiMode
        val isDark =
            (currentUiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES

        val bgResId =
            if (isDark) android.R.color.system_neutral1_800
            else android.R.color.system_neutral1_100

        val accentResId =
            if (isDark) android.R.color.system_accent1_100
            else android.R.color.system_accent1_500

        val bgColor = sysuiContext.getColor(bgResId)
        val accentColor = sysuiContext.getColor(accentResId)

        frameView.backgroundTintList = ColorStateList.valueOf(bgColor)
        iconView.imageTintList = ColorStateList.valueOf(accentColor)
        textView.setTextColor(accentColor)
    }

    private fun applyUiMode(mode: Int, packageName: String?) {
        iconView.setImageResource(
            when (mode) {
                Constants.MODE_SILENT -> R.drawable.ic_volume_ringer_mute
                Constants.MODE_VIBRATE -> R.drawable.ic_volume_ringer_vibrate
                Constants.MODE_RING, Constants.MODE_NONE -> R.drawable.ic_volume_ringer
                Constants.MODE_PRIORITY_ONLY -> R.drawable.ic_notifications_alert
                Constants.MODE_TOTAL_SILENCE -> R.drawable.ic_notifications_silence
                Constants.MODE_ALARMS_ONLY -> R.drawable.ic_alarm
                Constants.MODE_FLASHLIGHT_ON,
                Constants.MODE_FLASHLIGHT_BLINK -> R.drawable.ic_torch_on
                Constants.MODE_FLASHLIGHT_OFF -> R.drawable.ic_torch_off
                Constants.MODE_BRIGHTNESS_AUTO,
                Constants.MODE_BRIGHTNESS_BRIGHT,
                Constants.MODE_BRIGHTNESS_DARK -> R.drawable.ic_hbm
                else -> R.drawable.ic_info
            }
        )

        if (mode == Constants.MODE_APP_LAUNCH && !packageName.isNullOrEmpty()) {
            try {
                val pm = context.packageManager
                textView.text = pm.getApplicationInfo(packageName, 0).loadLabel(pm)
            } catch (_: PackageManager.NameNotFoundException) {
                textView.setText(R.string.alert_slider_mode_app_launch)
            }
        } else {
            textView.setText(
                when (mode) {
                    Constants.MODE_SILENT -> R.string.alert_slider_mode_silent
                    Constants.MODE_VIBRATE -> R.string.alert_slider_mode_vibration
                    Constants.MODE_RING -> R.string.alert_slider_mode_normal
                    Constants.MODE_NONE -> R.string.alert_slider_mode_normal
                    Constants.MODE_PRIORITY_ONLY -> R.string.alert_slider_mode_dnd_priority_only
                    Constants.MODE_TOTAL_SILENCE -> R.string.alert_slider_mode_dnd_total_silence
                    Constants.MODE_ALARMS_ONLY -> R.string.alert_slider_mode_dnd_alarms_only
                    Constants.MODE_FLASHLIGHT_ON -> R.string.alert_slider_mode_torch_on
                    Constants.MODE_FLASHLIGHT_OFF -> R.string.alert_slider_mode_torch_off
                    Constants.MODE_FLASHLIGHT_BLINK -> R.string.alert_slider_mode_torch_blink
                    Constants.MODE_BRIGHTNESS_AUTO -> R.string.alert_slider_mode_brightness_auto
                    Constants.MODE_BRIGHTNESS_BRIGHT -> R.string.alert_slider_mode_brightness_brightest
                    Constants.MODE_BRIGHTNESS_DARK -> R.string.alert_slider_mode_brightness_darkest
                    Constants.MODE_ROTATION_AUTO -> R.string.alert_slider_mode_rotation_auto
                    Constants.MODE_ROTATION_0 -> R.string.alert_slider_mode_rotation_0
                    Constants.MODE_ROTATION_90 -> R.string.alert_slider_mode_rotation_90
                    Constants.MODE_ROTATION_270 -> R.string.alert_slider_mode_rotation_270
                    Constants.MODE_APP_LAUNCH -> R.string.alert_slider_mode_app_launch
                    else -> R.string.alert_slider_mode_none
                }
            )
        }
        applyUiTheme()
    }

    private fun applyPositionAndBackground(endX: Int, endY: Int, position: Int) {
        window?.let {
            it.attributes =
                it.attributes.apply {
                    x = endX
                    y = endY
                }
        }
        frameView.setBackgroundResource(backgroundFor(rotation, position, flip))
    }

    private fun backgroundFor(rotation: Int, position: Int, flip: Boolean): Int {
        fun base(pos: Int): Int =
            when (pos) {
                POSITION_TOP ->
                    if (flip) R.drawable.alert_slider_top_flip else R.drawable.alert_slider_top
                POSITION_MIDDLE -> R.drawable.alert_slider_middle
                POSITION_BOTTOM ->
                    if (flip) R.drawable.alert_slider_bottom_flip else R.drawable.alert_slider_bottom
                else -> R.drawable.alert_slider_middle
            }

        return when (rotation) {
            Surface.ROTATION_90 ->
                when (position) {
                    POSITION_TOP ->
                        if (flip) R.drawable.alert_slider_top_90_flip else R.drawable.alert_slider_top_90
                    POSITION_BOTTOM ->
                        if (flip) R.drawable.alert_slider_bottom_90_flip else R.drawable.alert_slider_bottom_90
                    else -> R.drawable.alert_slider_middle
                }
            Surface.ROTATION_270 ->
                when (position) {
                    POSITION_TOP ->
                        if (flip) R.drawable.alert_slider_top_270_flip else R.drawable.alert_slider_top_270
                    POSITION_BOTTOM ->
                        if (flip) R.drawable.alert_slider_bottom_270_flip else R.drawable.alert_slider_bottom_270
                    else -> R.drawable.alert_slider_middle
                }
            else -> base(position)
        }
    }

    override fun show() {
        dialogView.alpha = 0f
        super.show()
        dialogView
            .animate()
            .alpha(1f)
            .setDuration(200)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    override fun dismiss() {
        dialogView
            .animate()
            .alpha(0f)
            .setDuration(200)
            .setInterpolator(AccelerateInterpolator())
            .withEndAction { super.dismiss() }
            .start()
    }

    companion object {
        private const val TAG = "AlertSliderDialog"
        const val POSITION_TOP = 1
        const val POSITION_MIDDLE = 2
        const val POSITION_BOTTOM = 3
    }
}
