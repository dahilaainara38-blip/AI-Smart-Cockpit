package com.example.aismartcockpit.common.context;

/**
 * Request-scoped user and vehicle identifiers used by the assistant pipeline.
 *
 * <p>The application currently runs as a single-vehicle demo, but keeping the
 * scope explicit prevents the agent workflow from accumulating more hard-coded
 * identifiers.</p>
 */
public record CockpitRequestContext(
		String userId,
		String vehicleId
) {

	public static final String DEFAULT_USER_ID = "demo-user";
	public static final String DEFAULT_VEHICLE_ID = "CAR-001";
	public static final String HEADER_USER_ID = "X-User-Id";
	public static final String HEADER_VEHICLE_ID = "X-Vehicle-Id";

	public static final CockpitRequestContext DEFAULT =
			new CockpitRequestContext(DEFAULT_USER_ID, DEFAULT_VEHICLE_ID);

	public static CockpitRequestContext of(String userId, String vehicleId) {
		String resolvedUser = userId == null || userId.isBlank()
				? DEFAULT_USER_ID
				: userId.trim();
		String resolvedVehicle = vehicleId == null || vehicleId.isBlank()
				? DEFAULT_VEHICLE_ID
				: vehicleId.trim();
		return new CockpitRequestContext(resolvedUser, resolvedVehicle);
	}
}
