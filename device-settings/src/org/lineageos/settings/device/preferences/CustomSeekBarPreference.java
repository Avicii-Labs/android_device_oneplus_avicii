/*
 * Copyright (C) 2016-2023 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.lineageos.settings.device.preferences;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.PorterDuff;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.res.TypedArrayUtils;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settingslib.Utils;
import com.google.android.material.slider.LabelFormatter;
import com.google.android.material.slider.Slider;

import org.lineageos.settings.device.R;

public class CustomSeekBarPreference extends Preference {
    protected final String TAG = getClass().getName();
    protected static final String ANDROIDNS = "http://schemas.android.com/apk/res/android";

    protected int mInterval = 1;
    protected boolean mShowSign = false;
    protected String mUnits = "";
    protected boolean mContinuousUpdates = false;

    protected int mMinValue = 0;
    protected int mMaxValue = 100;
    protected boolean mDefaultValueExists = false;
    protected int mDefaultValue;
    protected boolean mDefaultValueTextExists = false;
    protected String mDefaultValueText;

    protected int mValue;

    protected TextView mValueTextView;
    protected ImageView mResetImageView;
    protected ImageView mMinusImageView;
    protected ImageView mPlusImageView;
    protected Slider mSlider;

    protected boolean mTrackingTouch = false;
    protected int mTrackingValue;

    public CustomSeekBarPreference(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);

        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.CustomSeekBarPreference);
        try {
            mMinValue = a.getInt(R.styleable.CustomSeekBarPreference_min, mMinValue);
            mInterval = Math.max(1, a.getInt(R.styleable.CustomSeekBarPreference_interval, mInterval));
            mShowSign = a.getBoolean(R.styleable.CustomSeekBarPreference_showSign, mShowSign);
            String units = a.getString(R.styleable.CustomSeekBarPreference_units);
            if (units != null) {
                mUnits = " " + units;
            }
            mContinuousUpdates = a.getBoolean(
                    R.styleable.CustomSeekBarPreference_continuousUpdates, mContinuousUpdates);
            String defaultValueText = a.getString(R.styleable.CustomSeekBarPreference_defaultValueText);
            mDefaultValueTextExists = defaultValueText != null && !defaultValueText.isEmpty();
            if (mDefaultValueTextExists) {
                mDefaultValueText = defaultValueText;
            }
        } finally {
            a.recycle();
        }

        mMaxValue = attrs != null ? attrs.getAttributeIntValue(ANDROIDNS, "max", mMaxValue) : mMaxValue;
        if (mMaxValue < mMinValue) {
            mMaxValue = mMinValue;
        }
        String defaultValue = attrs != null ? attrs.getAttributeValue(ANDROIDNS, "defaultValue") : null;
        mDefaultValueExists = defaultValue != null && !defaultValue.isEmpty();
        if (mDefaultValueExists) {
            mDefaultValue = getLimitedValue(Integer.parseInt(defaultValue));
            mValue = mDefaultValue;
        } else {
            mValue = mMinValue;
        }

        setLayoutResource(R.layout.custom_seekbar_preference);
    }

    public CustomSeekBarPreference(Context context, AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, 0);
    }

    public CustomSeekBarPreference(Context context, AttributeSet attrs) {
        this(context, attrs, TypedArrayUtils.getAttr(context,
                androidx.preference.R.attr.preferenceStyle,
                android.R.attr.preferenceStyle));
    }

    public CustomSeekBarPreference(Context context) {
        this(context, null);
    }

    @Override
    public void onDependencyChanged(Preference dependency, boolean disableDependent) {
        super.onDependencyChanged(dependency, disableDependent);
        setShouldDisableView(true);
        if (mSlider != null) {
            mSlider.setEnabled(!disableDependent);
        }
        if (mResetImageView != null) {
            mResetImageView.setEnabled(!disableDependent);
        }
        if (mPlusImageView != null) {
            mPlusImageView.setEnabled(!disableDependent);
        }
        if (mMinusImageView != null) {
            mMinusImageView.setEnabled(!disableDependent);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);

        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);

        View sliderView = holder.findViewById(R.id.slider);
        mSlider = sliderView instanceof Slider ? (Slider) sliderView : null;
        mValueTextView = (TextView) holder.findViewById(R.id.value);
        mResetImageView = (ImageView) holder.findViewById(R.id.reset);
        mMinusImageView = (ImageView) holder.findViewById(R.id.minus);
        mPlusImageView = (ImageView) holder.findViewById(R.id.plus);

        configureSlider();
        updateValueViews();

        if (mResetImageView != null) {
            mResetImageView.setOnClickListener(view ->
                    Toast.makeText(getContext(),
                            getContext().getString(R.string.custom_seekbar_default_value_to_set,
                                    getTextValue(mDefaultValue)),
                            Toast.LENGTH_LONG).show());
            mResetImageView.setOnLongClickListener(view -> {
                setValue(mDefaultValue, true);
                return true;
            });
        }
        if (mMinusImageView != null) {
            mMinusImageView.setOnClickListener(view -> setValue(mValue - mInterval, true));
            mMinusImageView.setOnLongClickListener(view -> {
                setValue(mMaxValue - mMinValue > mInterval * 2 && mMaxValue + mMinValue < mValue * 2
                        ? Math.floorDiv(mMaxValue + mMinValue, 2)
                        : mMinValue, true);
                return true;
            });
        }
        if (mPlusImageView != null) {
            mPlusImageView.setOnClickListener(view -> setValue(mValue + mInterval, true));
            mPlusImageView.setOnLongClickListener(view -> {
                setValue(mMaxValue - mMinValue > mInterval * 2 && mMaxValue + mMinValue > mValue * 2
                        ? -1 * Math.floorDiv(-1 * (mMaxValue + mMinValue), 2)
                        : mMaxValue, true);
                return true;
            });
        }
    }

    private void configureSlider() {
        if (mSlider == null) {
            return;
        }
        mSlider.clearOnChangeListeners();
        mSlider.clearOnSliderTouchListeners();

        // Ensure valid range even if min == max
        float from = mMinValue;
        float to = mMaxValue > mMinValue ? mMaxValue : mMinValue + 1;

        try {
            mSlider.setStepSize(0f);
            mSlider.setValueFrom(from);
            mSlider.setValueTo(to);
            int clamped = getLimitedValue(mValue);
            mSlider.setValue(clamped);
            if (((int) (to - from)) % mInterval == 0 && ((clamped - mMinValue) % mInterval == 0)) {
                mSlider.setStepSize(mInterval);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            Log.e(TAG, "Failed configuring M3E Slider range [" + from + ", " + to + "]", e);
        }

        mSlider.setEnabled(isEnabled() && mMaxValue > mMinValue);
        mSlider.setLabelBehavior(LabelFormatter.LABEL_WITHIN_BOUNDS);
        mSlider.setLabelFormatter(value -> getTextValue(snapToInterval(Math.round(value))));

        mSlider.addOnSliderTouchListener(new Slider.OnSliderTouchListener() {
            @Override
            public void onStartTrackingTouch(@NonNull Slider slider) {
                mTrackingValue = mValue;
                mTrackingTouch = true;
            }

            @Override
            public void onStopTrackingTouch(@NonNull Slider slider) {
                mTrackingTouch = false;
                if (!mContinuousUpdates) {
                    applyNewValue(snapToInterval(Math.round(slider.getValue())));
                }
                notifyChanged();
            }
        });

        mSlider.addOnChangeListener((slider, value, fromUser) -> {
            if (!fromUser) {
                return;
            }
            int newValue = snapToInterval(Math.round(value));
            if (mTrackingTouch && !mContinuousUpdates) {
                mTrackingValue = newValue;
                updateValueViews();
            } else {
                applyNewValue(newValue);
            }
        });
    }

    private void applyNewValue(int newValue) {
        newValue = getLimitedValue(newValue);
        if (mValue == newValue) {
            return;
        }
        if (!callChangeListener(newValue)) {
            if (mSlider != null) {
                mSlider.setValue(getLimitedValue(mValue));
            }
            return;
        }
        changeValue(newValue);
        persistInt(newValue);
        mValue = newValue;
        updateValueViews();
    }

    protected int snapToInterval(int v) {
        int clamped = getLimitedValue(v);
        if (mInterval <= 1) {
            return clamped;
        }
        int steps = Math.round((clamped - mMinValue) / (float) mInterval);
        return getLimitedValue(mMinValue + (steps * mInterval));
    }

    protected int getLimitedValue(int v) {
        return v < mMinValue ? mMinValue : (v > mMaxValue ? mMaxValue : v);
    }

    protected int getSeekValue(int v) {
        return 0 - Math.floorDiv(mMinValue - v, mInterval);
    }

    protected String getTextValue(int v) {
        if (mDefaultValueTextExists && mDefaultValueExists && v == mDefaultValue) {
            return mDefaultValueText;
        }
        return (mShowSign && v > 0 ? "+" : "") + v + mUnits;
    }

    protected void updateValueViews() {
        if (mValueTextView != null) {
            if (!mTrackingTouch || mContinuousUpdates) {
                if (mDefaultValueTextExists && mDefaultValueExists && mValue == mDefaultValue) {
                    mValueTextView.setText(mDefaultValueText + " ("
                            + getContext().getString(R.string.custom_seekbar_default_value) + ")");
                } else {
                    mValueTextView.setText(getContext().getString(R.string.custom_seekbar_value,
                            getTextValue(mValue))
                            + (mDefaultValueExists && mValue == mDefaultValue
                            ? " (" + getContext().getString(R.string.custom_seekbar_default_value) + ")"
                            : ""));
                }
            } else {
                if (mDefaultValueTextExists && mDefaultValueExists && mTrackingValue == mDefaultValue) {
                    mValueTextView.setText("[" + mDefaultValueText + "]");
                } else {
                    mValueTextView.setText(getContext().getString(R.string.custom_seekbar_value,
                            "[" + getTextValue(mTrackingValue) + "]"));
                }
            }
        }
        if (mResetImageView != null) {
            if (!mDefaultValueExists || mValue == mDefaultValue || mTrackingTouch) {
                mResetImageView.setVisibility(View.INVISIBLE);
            } else {
                mResetImageView.setVisibility(View.VISIBLE);
            }
        }
        int disabledColor = Utils.getColorAttrDefaultColor(
                getContext(), android.R.attr.textColorTertiary);
        int enabledColor = Utils.getColorAttrDefaultColor(
                getContext(), android.R.attr.textColorPrimary);
        if (mMinusImageView != null) {
            boolean atMin = mValue <= mMinValue || mTrackingTouch;
            mMinusImageView.setClickable(!atMin);
            mMinusImageView.setColorFilter(atMin ? disabledColor : enabledColor,
                    PorterDuff.Mode.SRC_IN);
        }
        if (mPlusImageView != null) {
            boolean atMax = mValue >= mMaxValue || mTrackingTouch;
            mPlusImageView.setClickable(!atMax);
            mPlusImageView.setColorFilter(atMax ? disabledColor : enabledColor,
                    PorterDuff.Mode.SRC_IN);
        }
    }

    protected void changeValue(int newValue) {
        // for subclasses
    }

    @Override
    protected void onSetInitialValue(boolean restoreValue, Object defaultValue) {
        if (restoreValue) {
            mValue = getPersistedInt(mValue);
        }
    }

    @Override
    public void setDefaultValue(Object defaultValue) {
        if (defaultValue instanceof Integer) {
            setDefaultValue((Integer) defaultValue, mSlider != null);
        } else {
            setDefaultValue(defaultValue == null ? (String) null : defaultValue.toString(),
                    mSlider != null);
        }
    }

    public void setDefaultValue(int newValue, boolean update) {
        newValue = getLimitedValue(newValue);
        if (!mDefaultValueExists || mDefaultValue != newValue) {
            mDefaultValueExists = true;
            mDefaultValue = newValue;
            if (update) {
                updateValueViews();
            }
        }
    }

    public void setDefaultValue(String newValue, boolean update) {
        if (mDefaultValueExists && (newValue == null || newValue.isEmpty())) {
            mDefaultValueExists = false;
            if (update) {
                updateValueViews();
            }
        } else if (newValue != null && !newValue.isEmpty()) {
            setDefaultValue(Integer.parseInt(newValue), update);
        }
    }

    public void setValue(int newValue) {
        mValue = getLimitedValue(newValue);
        if (mSlider != null) {
            mSlider.setValue(mValue);
        }
        updateValueViews();
    }

    public void setValue(int newValue, boolean update) {
        newValue = getLimitedValue(newValue);
        if (mValue != newValue) {
            if (update) {
                applyNewValue(newValue);
                if (mSlider != null) {
                    mSlider.setValue(mValue);
                }
            } else {
                mValue = newValue;
                updateValueViews();
            }
        }
    }

    public int getValue() {
        return mValue;
    }

    public void setMax(int max) {
        mMaxValue = Math.max(mMinValue, max);
        mValue = getLimitedValue(mValue);
        configureSlider();
        updateValueViews();
    }

    public void setMin(int min) {
        mMinValue = Math.min(mMaxValue, min);
        mValue = getLimitedValue(mValue);
        configureSlider();
        updateValueViews();
    }

    public void refresh(int newValue) {
        setValue(newValue, mSlider != null);
    }
}
