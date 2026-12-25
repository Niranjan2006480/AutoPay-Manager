package com.autopaymanager.service;

import com.autopaymanager.dto.request.UpdatePreferenceRequest;
import com.autopaymanager.dto.response.UserPreferenceResponse;
import com.autopaymanager.entity.User;
import com.autopaymanager.entity.UserPreference;
import com.autopaymanager.exception.ResourceNotFoundException;
import com.autopaymanager.repository.UserPreferenceRepository;
import com.autopaymanager.repository.UserRepository;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserPreferenceService {

    public static final String DEFAULT_REMINDER_DAYS_CSV = "7,1,0";

    private final UserPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;

    public UserPreferenceService(UserPreferenceRepository preferenceRepository, UserRepository userRepository) {
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public UserPreference getOrCreatePreference(Long userId) {
        return preferenceRepository.findByUserId(userId)
                .orElseGet(() -> {
                    User user = userRepository.findById(userId)
                            .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
                    return preferenceRepository.save(new UserPreference(user));
                });
    }

    @Transactional
    public UserPreferenceResponse getPreferenceDto(Long userId) {
        return UserPreferenceResponse.fromEntity(getOrCreatePreference(userId));
    }

    @Transactional
    public UserPreferenceResponse updatePreference(Long userId, UpdatePreferenceRequest request) {
        UserPreference pref = getOrCreatePreference(userId);
        List<Integer> parsedDays = parseAndValidateReminderDays(request.getReminderDaysCsv());
        String normalizedCsv = parsedDays.stream().map(String::valueOf).collect(Collectors.joining(","));

        validateTimezone(request.getTimezoneId());

        pref.setReminderDaysCsv(normalizedCsv);
        pref.setDefaultCurrency(request.getDefaultCurrency().trim().toUpperCase());
        pref.setTimezoneId(request.getTimezoneId().trim());
        pref.setHighSpendThreshold(request.getHighSpendThreshold());
        pref.setInAppNotificationsEnabled(request.getInAppNotificationsEnabled());
        pref.setOverdueAlertsEnabled(request.getOverdueAlertsEnabled());
        pref.setTrialRemindersEnabled(request.getTrialRemindersEnabled());

        return UserPreferenceResponse.fromEntity(preferenceRepository.save(pref));
    }

    @Transactional(readOnly = true)
    public int[] getReminderOffsetsForUser(Long userId) {
        String csv = preferenceRepository.findByUserId(userId)
                .map(UserPreference::getReminderDaysCsv)
                .orElse(DEFAULT_REMINDER_DAYS_CSV);
        List<Integer> days = parseAndValidateReminderDays(csv);
        int[] arr = new int[days.size()];
        for (int i = 0; i < days.size(); i++) {
            arr[i] = days.get(i);
        }
        return arr;
    }

    @Transactional(readOnly = true)
    public ZoneId getUserZoneId(Long userId) {
        String tz = preferenceRepository.findByUserId(userId)
                .map(UserPreference::getTimezoneId)
                .orElse("Asia/Kolkata");
        try {
            return ZoneId.of(tz);
        } catch (Exception ex) {
            return ZoneId.of("Asia/Kolkata");
        }
    }

    public List<Integer> parseAndValidateReminderDays(String csv) {
        if (csv == null || csv.isBlank()) {
            throw new IllegalArgumentException("At least one reminder interval (e.g. 7,3,1,0) is required");
        }
        Set<Integer> unique = new TreeSet<>(Comparator.reverseOrder());
        for (String token : csv.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int day;
            try {
                day = Integer.parseInt(trimmed);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Reminder interval must be whole days: " + trimmed);
            }
            if (day < 0 || day > 90) {
                throw new IllegalArgumentException("Reminder interval must be between 0 and 90 days: " + day);
            }
            unique.add(day);
        }
        if (unique.isEmpty()) {
            throw new IllegalArgumentException("At least one reminder interval is required");
        }
        return new ArrayList<>(unique);
    }

    private void validateTimezone(String timezoneId) {
        try {
            ZoneId.of(timezoneId.trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid timezone ID: " + timezoneId);
        }
    }
}
