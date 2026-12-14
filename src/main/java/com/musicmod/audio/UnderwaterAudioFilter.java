package com.musicmod.audio;

/**
 * 水下音效：1200Hz 低通 + 短混响。
 *
 * 目标不是做成“闷罐头”，而是：
 * - 1200Hz 二阶巴特沃斯低通，保留人声主体，只压掉空气感和齿音；
 * - 15ms 预延迟 + 约 0.45s 的短混响，湿声只占约 22%，有空间感但不拖；
 * - 混响返回先做 180Hz 高通，避免低频堆积成“糊”；
 * - 25ms 过渡，入水/出水尽量干脆，不爆音；
 * - 1.3 倍补偿 + 软限幅，响度接近岸上。
 *
 * 只处理 16bit 小端 PCM；其他格式自动旁路。
 */
final class UnderwaterAudioFilter {
    private static final float CUTOFF_HZ = 1200.0F;
    private static final float Q = 0.70710678F;
    private static final float RAMP_SECONDS = 0.025F;
    private static final float MAKEUP_GAIN = 1.30F;
    private static final float WET_LEVEL = 0.22F;
    private static final float REVERB_RETURN = 0.55F;
    private static final float REVERB_HP_HZ = 180.0F;

    private boolean enabled;
    private int channels;
    private float sampleRate;
    private volatile boolean target;
    private float mix;

    private final Biquad[] lowPass = new Biquad[2];
    private final Reverb[] reverbs = new Reverb[2];
    private final float[] hpState = new float[2];

    UnderwaterAudioFilter() {
        lowPass[0] = new Biquad();
        lowPass[1] = new Biquad();
    }

    synchronized void configure(float sampleRate, int channels, int sampleSizeBits, boolean bigEndian) {
        this.enabled = sampleSizeBits == 16 && channels >= 1 && channels <= 2 && !bigEndian;
        this.sampleRate = sampleRate;
        this.channels = channels;
        this.mix = 0.0F;
        for (Biquad filter : lowPass) {
            filter.reset();
            filter.setLowPass(sampleRate, CUTOFF_HZ, Q);
        }
        reverbs[0] = enabled ? new Reverb(sampleRate, false) : null;
        reverbs[1] = enabled ? new Reverb(sampleRate, true) : null;
        hpState[0] = 0.0F;
        hpState[1] = 0.0F;
    }

    void setUnderwater(boolean underwater) {
        this.target = underwater;
    }

    synchronized void reset() {
        mix = 0.0F;
        for (Biquad filter : lowPass) filter.reset();
        for (Reverb reverb : reverbs) {
            if (reverb != null) reverb.reset();
        }
        hpState[0] = 0.0F;
        hpState[1] = 0.0F;
    }

    synchronized void process(byte[] pcm, int offset, int length) {
        if (!enabled || channels <= 0) return;
        int frameSize = channels * 2;
        int end = offset + (length - length % frameSize);
        if (end <= offset) return;
        if (!target && mix <= 0.0001F) {
            if (mix != 0.0F) {
                mix = 0.0F;
                reset();
            }
            return;
        }

        final float ramp = 1.0F / Math.max(1.0F, sampleRate * RAMP_SECONDS);
        final float hpCoef = 1.0F - (float) Math.exp(-2.0 * Math.PI * REVERB_HP_HZ / Math.max(1.0F, sampleRate));
        for (int i = offset; i < end; i += frameSize) {
            mix += (target ? 1.0F - mix : -mix) * ramp;
            if (mix < 0.0F) mix = 0.0F;
            if (mix > 1.0F) mix = 1.0F;

            for (int ch = 0; ch < channels; ch++) {
                int idx = i + ch * 2;
                int lo = pcm[idx] & 0xFF;
                int hi = pcm[idx + 1];
                float dry = (short) ((hi << 8) | lo) / 32768.0F;

                float filtered = lowPass[ch].process(dry);
                Reverb reverb = reverbs[ch];
                float wet = 0.0F;
                if (reverb != null) {
                    float raw = reverb.process(filtered);
                    // 混响返回做一阶高通，避免低频堆积发闷、发糊。
                    hpState[ch] += (raw - hpState[ch]) * hpCoef;
                    wet = raw - hpState[ch];
                }

                float processed = filtered * MAKEUP_GAIN + wet * REVERB_RETURN * WET_LEVEL * 4.0F;
                processed = (float) Math.tanh(processed);
                float out = dry + (processed - dry) * mix;

                int s = (int) (out * 32767.0F);
                if (s > 32767) s = 32767;
                if (s < -32768) s = -32768;
                pcm[idx] = (byte) (s & 0xFF);
                pcm[idx + 1] = (byte) ((s >> 8) & 0xFF);
            }
        }
    }

    /** 二阶巴特沃斯低通。 */
    private static final class Biquad {
        private float b0, b1, b2, a1, a2;
        private float x1, x2, y1, y2;

        void setLowPass(float fs, float cutoff, float q) {
            double w0 = 2.0 * Math.PI * cutoff / fs;
            double cos = Math.cos(w0);
            double sin = Math.sin(w0);
            double alpha = sin / (2.0 * q);
            double a0 = 1.0 + alpha;
            b0 = (float) ((1.0 - cos) * 0.5 / a0);
            b1 = (float) ((1.0 - cos) / a0);
            b2 = b0;
            a1 = (float) (-2.0 * cos / a0);
            a2 = (float) ((1.0 - alpha) / a0);
            reset();
        }

        float process(float x) {
            float y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
            x2 = x1;
            x1 = x;
            y2 = y1;
            y1 = y;
            return y;
        }

        void reset() {
            x1 = x2 = y1 = y2 = 0.0F;
        }
    }

    /**
     * 小型 Schroeder 混响：4 个阻尼梳状滤波 + 2 个全通。
     * 左/右使用略有差异的延迟，得到自然宽度，而不是单声道重复。
     */
    private static final class Reverb {
        private final float[][] combBuffers;
        private final int[] combIndices;
        private final int[] combLengths;
        private final float[] combFilterState;
        private final int combCount = 4;
        private final float feedback = 0.72F;
        private final float damping = 0.28F;

        private final float[][] apBuffers;
        private final int[] apIndices;
        private final int[] apLengths;
        private final float apFeedback = 0.5F;

        private final float[] preDelay;
        private int preDelayIndex;

        Reverb(float sampleRate, boolean right) {
            int base = right ? 1 : 0;
            int[] combMs = right
                    ? new int[]{31, 37, 41, 43}
                    : new int[]{29, 31, 37, 41};
            int[] apMs = right ? new int[]{5, 2} : new int[]{5, 2};

            preDelay = new float[Math.max(1, (int) (sampleRate * 0.015F))];

            combBuffers = new float[combCount][];
            combIndices = new int[combCount];
            combLengths = new int[combCount];
            combFilterState = new float[combCount];
            for (int i = 0; i < combCount; i++) {
                int len = Math.max(1, (int) (sampleRate * (combMs[i] + base * 0.7F) / 1000.0F));
                combLengths[i] = len;
                combBuffers[i] = new float[len];
            }

            apBuffers = new float[apMs.length][];
            apIndices = new int[apMs.length];
            apLengths = new int[apMs.length];
            for (int i = 0; i < apMs.length; i++) {
                int len = Math.max(1, (int) (sampleRate * (apMs[i] + base * 0.4F) / 1000.0F));
                apLengths[i] = len;
                apBuffers[i] = new float[len];
            }
        }

        float process(float input) {
            preDelay[preDelayIndex] = input;
            if (++preDelayIndex >= preDelay.length) preDelayIndex = 0;
            float delayed = preDelay[preDelayIndex];

            float sum = 0.0F;
            for (int i = 0; i < combCount; i++) {
                float[] buffer = combBuffers[i];
                int index = combIndices[i];
                float out = buffer[index];
                combFilterState[i] = out * (1.0F - damping) + combFilterState[i] * damping;
                buffer[index] = delayed + combFilterState[i] * feedback;
                if (++combIndices[i] >= combLengths[i]) combIndices[i] = 0;
                sum += out;
            }
            float value = sum * 0.25F;

            for (int i = 0; i < apBuffers.length; i++) {
                float[] buffer = apBuffers[i];
                int index = apIndices[i];
                float buffered = buffer[index];
                float out = -value + buffered;
                buffer[index] = value + buffered * apFeedback;
                if (++apIndices[i] >= apLengths[i]) apIndices[i] = 0;
                value = out;
            }
            return value;
        }

        void reset() {
            for (float[] buffer : combBuffers) java.util.Arrays.fill(buffer, 0.0F);
            for (float[] buffer : apBuffers) java.util.Arrays.fill(buffer, 0.0F);
            java.util.Arrays.fill(preDelay, 0.0F);
            java.util.Arrays.fill(combIndices, 0);
            java.util.Arrays.fill(apIndices, 0);
            java.util.Arrays.fill(combFilterState, 0.0F);
            preDelayIndex = 0;
        }
    }
}
