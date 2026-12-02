package com.example.aismartcockpit.domain.service;

import com.example.aismartcockpit.domain.model.DomainCard;
import com.example.aismartcockpit.domain.model.DomainCardItem;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class MockWeatherService {

	private static final Set<String> KNOWN_CITIES = Set.of(
			"上海",
			"北京",
			"杭州",
			"深圳",
			"广州",
			"成都"
	);

	public WeatherResult tomorrow(String requestedCity) {
		return forecast(requestedCity, "明天");
	}

	public WeatherResult forecast(String requestedCity, String dateLabel) {
		String city = normalizeCity(requestedCity);
		return switch (city) {
			case "北京" -> new WeatherResult(
					city, dateLabel, "晴", 8, 19, false
			);
			case "杭州" -> new WeatherResult(
					city, dateLabel, "阵雨", 14, 20, true
			);
			case "深圳" -> new WeatherResult(
					city, dateLabel, "多云", 21, 27, false
			);
			case "广州" -> new WeatherResult(
					city, dateLabel, "雷阵雨", 22, 28, true
			);
			case "成都" -> new WeatherResult(
					city, dateLabel, "阴", 12, 18, false
			);
			default -> new WeatherResult(
					"上海", dateLabel, "小雨", 16, 22, true
			);
		};
	}

	public String resolveCity(String message) {
		return KNOWN_CITIES.stream()
				.filter(message::contains)
				.findFirst()
				.orElse("上海");
	}

	public DomainCard card(WeatherResult weather) {
		return new DomainCard(
				"WEATHER",
				weather.city() + " · " + weather.dateLabel(),
				weather.rainExpected() ? "RAIN" : "CLEAR",
				weather.condition() + "，"
						+ weather.lowCelsius() + "～"
						+ weather.highCelsius() + "°C",
				List.of(
						new DomainCardItem("天气", weather.condition()),
						new DomainCardItem(
								"温度",
								weather.lowCelsius() + "～"
										+ weather.highCelsius() + "°C"
						),
						new DomainCardItem(
								"出行提示",
								weather.rainExpected() ? "建议带伞" : "适合出行"
						)
				)
		);
	}

	private String normalizeCity(String requestedCity) {
		if (requestedCity == null || requestedCity.isBlank()) {
			return "上海";
		}
		return KNOWN_CITIES.stream()
				.filter(requestedCity::contains)
				.findFirst()
				.orElse("上海");
	}

	public record WeatherResult(
			String city,
			String dateLabel,
			String condition,
			int lowCelsius,
			int highCelsius,
			boolean rainExpected
	) {
	}
}
