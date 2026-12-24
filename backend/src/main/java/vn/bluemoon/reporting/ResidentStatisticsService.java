package vn.bluemoon.reporting;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.entity.ResidentChange;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentStatisticsService {
    private static final Pattern CLOSED_AGE_BAND = Pattern.compile("^(\\d+)-(\\d+)$");
    private static final Pattern OPEN_AGE_BAND = Pattern.compile("^(\\d+)\\+$");
    private static final Map<Resident.Gender, String> GENDER_LABELS = Map.of(
            Resident.Gender.MALE, "Nam",
            Resident.Gender.FEMALE, "Nữ",
            Resident.Gender.OTHER, "Khác",
            Resident.Gender.UNSPECIFIED, "Chưa xác định");
    private static final Map<ResidentChange.Type, String> CHANGE_LABELS = Map.of(
            ResidentChange.Type.ADD, "Thêm nhân khẩu",
            ResidentChange.Type.MOVE_IN, "Chuyển đến",
            ResidentChange.Type.MOVE_OUT, "Chuyển đi",
            ResidentChange.Type.TRANSFER, "Chuyển hộ",
            ResidentChange.Type.HEAD_CHANGE, "Thay đổi chủ hộ",
            ResidentChange.Type.SPLIT, "Tách hộ");

    private final ResidentStatisticsRepository repository;
    private final Clock clock;
    private final List<AgeBand> ageBands;

    public ResidentStatisticsService(
            ResidentStatisticsRepository repository,
            Clock clock,
            @Value("${bluemoon.statistics.resident.age-bands:0-17,18-59,60+}") String ageBandConfiguration) {
        this.repository = repository;
        this.clock = clock;
        this.ageBands = parseAgeBands(ageBandConfiguration);
    }

    @Transactional(readOnly = true)
    public ResidentStatisticsReport report(LocalDate fromDate, LocalDate toDate) {
        LocalDate asOfDate = LocalDate.now(clock);
        List<ResidentStatisticsReport.Distribution> genderDistribution = genderDistribution();
        List<ResidentStatisticsReport.Distribution> ageDistribution = ageDistribution(asOfDate);
        List<ResidentCategoryCount> changeCounts = repository.findChangeCounts(fromDate, toDate);
        Map<ResidentChange.Type, Long> changes = new EnumMap<>(ResidentChange.Type.class);
        for (ResidentCategoryCount count : changeCounts) {
            changes.put(ResidentChange.Type.valueOf(count.category()), count.count());
        }
        changes.merge(ResidentChange.Type.ADD, repository.countInitialHouseholdHeads(fromDate, toDate), Long::sum);
        List<ResidentStatisticsReport.ChangeTypeCount> changesByType = Arrays.stream(ResidentChange.Type.values())
                .map(type -> new ResidentStatisticsReport.ChangeTypeCount(
                        type.name(), CHANGE_LABELS.get(type), changes.getOrDefault(type, 0L)))
                .toList();
        long totalChanges = changesByType.stream().mapToLong(ResidentStatisticsReport.ChangeTypeCount::count).sum();
        ResidentResidenceCounts residenceCounts = repository.findCurrentResidenceCounts(asOfDate);

        return new ResidentStatisticsReport(
                asOfDate,
                new ResidentStatisticsReport.ChangePeriod(fromDate, toDate),
                new ResidentStatisticsReport.Summary(
                        repository.countActiveHouseholds(),
                        repository.countCurrentResidents()),
                genderDistribution,
                ageDistribution,
                new ResidentStatisticsReport.ResidenceCounts(
                        residenceCounts.temporaryStay(), residenceCounts.temporaryAbsence()),
                changesByType,
                totalChanges);
    }

    private List<ResidentStatisticsReport.Distribution> genderDistribution() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ResidentCategoryCount count : repository.findCurrentGenderCounts()) {
            counts.put(count.category(), count.count());
        }
        return Arrays.stream(Resident.Gender.values())
                .map(gender -> new ResidentStatisticsReport.Distribution(
                        gender.name(), GENDER_LABELS.get(gender), counts.getOrDefault(gender.name(), 0L)))
                .toList();
    }

    private List<ResidentStatisticsReport.Distribution> ageDistribution(LocalDate asOfDate) {
        Map<Integer, Long> ages = new LinkedHashMap<>();
        for (ResidentAgeCount count : repository.findCurrentAgeCounts(asOfDate)) {
            ages.put(count.age(), count.count());
        }
        List<ResidentStatisticsReport.Distribution> result = new ArrayList<>();
        for (AgeBand band : ageBands) {
            long count = ages.entrySet().stream()
                    .filter(entry -> band.contains(entry.getKey()))
                    .mapToLong(Map.Entry::getValue)
                    .sum();
            result.add(new ResidentStatisticsReport.Distribution(band.label(), band.label(), count));
        }
        return List.copyOf(result);
    }

    private List<AgeBand> parseAgeBands(String configuration) {
        if (configuration == null || configuration.isBlank()) {
            throw new IllegalStateException("bluemoon.statistics.resident.age-bands must not be empty.");
        }
        String[] parts = configuration.split(",", -1);
        List<AgeBand> result = new ArrayList<>();
        int nextMinimum = 0;
        for (int index = 0; index < parts.length; index++) {
            String value = parts[index].trim();
            Matcher closed = CLOSED_AGE_BAND.matcher(value);
            Matcher open = OPEN_AGE_BAND.matcher(value);
            try {
                if (closed.matches()) {
                    int minimum = Integer.parseInt(closed.group(1));
                    int maximum = Integer.parseInt(closed.group(2));
                    if (minimum != nextMinimum || maximum < minimum || index == parts.length - 1) {
                        throw invalidAgeBands();
                    }
                    result.add(new AgeBand(value, minimum, maximum));
                    nextMinimum = maximum + 1;
                } else if (open.matches()) {
                    int minimum = Integer.parseInt(open.group(1));
                    if (minimum != nextMinimum || index != parts.length - 1) {
                        throw invalidAgeBands();
                    }
                    result.add(new AgeBand(value, minimum, null));
                } else {
                    throw invalidAgeBands();
                }
            } catch (NumberFormatException exception) {
                throw invalidAgeBands();
            }
        }
        return List.copyOf(result);
    }

    private IllegalStateException invalidAgeBands() {
        return new IllegalStateException(
                "Age bands must cover ages from 0 without gaps or overlaps and end with an open range, e.g. 0-17,18-59,60+.");
    }

    private record AgeBand(String label, int minimum, Integer maximum) {
        boolean contains(int age) {
            return age >= minimum && (maximum == null || age <= maximum);
        }
    }
}
