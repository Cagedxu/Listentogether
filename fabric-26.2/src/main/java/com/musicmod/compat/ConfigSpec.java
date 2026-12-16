package com.musicmod.compat;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.Function;

/**
 * 轻量配置规格，替代 ForgeConfigSpec。
 * 保留与 ForgeConfigSpec 相近的 Builder / Value API，配置文件为 UTF-8 properties。
 */
public class ConfigSpec {

    private final List<Value<?>> values;
    private boolean loaded = false;
    private File file;

    private ConfigSpec(List<Value<?>> values) {
        this.values = values;
    }

    public static class Builder {
        private final List<Value<?>> values = new ArrayList<>();
        private String path = "";

        public Builder comment(String... comments) {
            return this;
        }

        public Builder push(String section) {
            path = path.isEmpty() ? section : path + "." + section;
            return this;
        }

        public Builder pop() {
            int dot = path.lastIndexOf('.');
            path = dot < 0 ? "" : path.substring(0, dot);
            return this;
        }

        private String join(String name) {
            return path.isEmpty() ? name : path + "." + name;
        }

        public DoubleValue defineInRange(String name, double defaultValue, double min, double max) {
            DoubleValue value = new DoubleValue(join(name), defaultValue, min, max);
            values.add(value);
            return value;
        }

        public BooleanValue define(String name, boolean defaultValue) {
            BooleanValue value = new BooleanValue(join(name), defaultValue);
            values.add(value);
            return value;
        }

        public ConfigValue<String> define(String name, String defaultValue) {
            ConfigValue<String> value = new ConfigValue<>(join(name), defaultValue,
                    s -> s, s -> s);
            values.add(value);
            return value;
        }

        public <T extends Enum<T>> EnumValue<T> defineEnum(String name, T defaultValue) {
            EnumValue<T> value = new EnumValue<>(join(name), defaultValue);
            values.add(value);
            return value;
        }

        public ConfigSpec build() {
            return new ConfigSpec(new ArrayList<>(values));
        }
    }

    public boolean isLoaded() {
        return loaded;
    }

    /** 读取配置文件；文件不存在时写入默认值。 */
    public void load(File file) {
        this.file = file;
        Properties properties = new Properties();
        if (file != null && file.isFile()) {
            try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (Exception ignored) {
                properties.clear();
            }
        }
        for (Value<?> value : values) {
            value.read(properties);
        }
        loaded = true;
        if (file != null && !file.isFile()) {
            save();
        }
    }

    public void save() {
        if (!loaded || file == null) return;
        Properties properties = new Properties();
        for (Value<?> value : values) {
            properties.setProperty(value.path, value.write());
        }
        try {
            File parent = file.getParentFile();
            if (parent != null) Files.createDirectories(parent.toPath());
            try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
                properties.store(writer, "一起听 configuration");
            }
        } catch (Exception ignored) {
        }
    }

    public static class Value<T> {
        protected final String path;
        protected final T defaultValue;
        private final Function<String, T> parser;
        private final Function<T, String> writer;
        protected T value;

        Value(String path, T defaultValue, Function<String, T> parser, Function<T, String> writer) {
            this.path = path;
            this.defaultValue = defaultValue;
            this.value = defaultValue;
            this.parser = parser;
            this.writer = writer;
        }

        public T get() {
            return value;
        }

        public void set(T value) {
            this.value = value == null ? defaultValue : value;
        }

        @SuppressWarnings("unchecked")
        private void read(Properties properties) {
            String raw = properties.getProperty(path);
            if (raw == null) {
                value = defaultValue;
                return;
            }
            try {
                value = parser.apply(raw.trim());
            } catch (Exception e) {
                value = defaultValue;
            }
            if (value == null) value = defaultValue;
        }

        private String write() {
            return writer.apply(value);
        }
    }

    public static class ConfigValue<T> extends Value<T> {
        public ConfigValue(String path, T defaultValue, Function<String, T> parser,
                           Function<T, String> writer) {
            super(path, defaultValue, parser, writer);
        }
    }

    public static class BooleanValue extends Value<Boolean> {
        BooleanValue(String path, boolean defaultValue) {
            super(path, defaultValue, Boolean::parseBoolean, String::valueOf);
        }
    }

    public static class DoubleValue extends Value<Double> {
        private final double min;
        private final double max;

        DoubleValue(String path, double defaultValue, double min, double max) {
            super(path, defaultValue, Double::parseDouble, String::valueOf);
            this.min = min;
            this.max = max;
        }

        public float floatValue() {
            return value.floatValue();
        }

        @Override
        public void set(Double value) {
            if (value == null) {
                super.set(defaultValue);
            } else {
                super.set(Math.max(min, Math.min(max, value)));
            }
        }
    }

    public static class EnumValue<T extends Enum<T>> extends Value<T> {
        EnumValue(String path, T defaultValue) {
            super(path, defaultValue,
                    raw -> Enum.valueOf(defaultValue.getDeclaringClass(), raw),
                    Enum::name);
        }
    }
}
