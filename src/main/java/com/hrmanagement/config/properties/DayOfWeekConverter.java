package com.hrmanagement.config.properties;

import java.time.DayOfWeek;
import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationPropertiesBinding;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Lets config use short day names ("MON,TUE") as well as full names ("MONDAY"). */
@Component
@ConfigurationPropertiesBinding
public class DayOfWeekConverter implements Converter<String, DayOfWeek> {

    @Override
    public DayOfWeek convert(String source) {
        String value = source.trim().toUpperCase(Locale.ROOT);
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day.name().equals(value) || day.name().startsWith(value) && value.length() == 3) {
                return day;
            }
        }
        throw new IllegalArgumentException("Invalid day of week: " + source);
    }
}
