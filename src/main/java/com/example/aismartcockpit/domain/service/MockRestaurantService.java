package com.example.aismartcockpit.domain.service;

import com.example.aismartcockpit.domain.model.DomainCard;
import com.example.aismartcockpit.domain.model.DomainCardItem;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MockRestaurantService {

	private static final List<Restaurant> RESTAURANTS = List.of(
			new Restaurant("南岸小馆", "本帮菜", 860, 4.8, true, 68),
			new Restaurant("江畔面屋", "面馆", 1_200, 4.6, true, 32),
			new Restaurant("梧桐食集", "融合菜", 1_800, 4.7, false, 85)
	);

	public List<Restaurant> nearby(String city) {
		return RESTAURANTS;
	}

	public DomainCard card(String city, List<Restaurant> restaurants) {
		return new DomainCard(
				"RESTAURANTS",
				city + " · 附近餐厅",
				"NEARBY",
				"按距离优先推荐 " + restaurants.size() + " 家餐厅",
				restaurants.stream()
						.map(restaurant -> new DomainCardItem(
								restaurant.name() + " · " + restaurant.category(),
								"¥" + restaurant.pricePerPerson() + "/人 · "
										+ restaurant.rating() + "分 · "
										+ distance(restaurant.distanceMeters())
										+ " · "
										+ (restaurant.open() ? "营业中" : "休息中")
						))
						.toList()
		);
	}

	private String distance(int meters) {
		if (meters < 1_000) {
			return meters + "m";
		}
		return "%.1fkm".formatted(meters / 1_000.0);
	}

	public record Restaurant(
			String name,
			String category,
			int distanceMeters,
			double rating,
			boolean open,
			int pricePerPerson
	) {
	}
}
