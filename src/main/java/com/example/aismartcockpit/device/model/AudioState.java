package com.example.aismartcockpit.device.model;

public record AudioState(
		int volume,
		boolean muted,
		boolean playing,
		String track,
		String artist
) {

	public static AudioState initial() {
		return new AudioState(35, false, false, "", "");
	}
}
