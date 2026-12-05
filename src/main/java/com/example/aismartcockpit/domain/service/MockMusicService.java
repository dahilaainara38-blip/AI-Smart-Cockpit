package com.example.aismartcockpit.domain.service;

import com.example.aismartcockpit.domain.model.DomainCard;
import com.example.aismartcockpit.domain.model.DomainCardItem;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MockMusicService {

	private static final List<MusicTrack> TRACKS = List.of(
			new MusicTrack("TRACK-001", "城市夜航", "林间电台", 218),
			new MusicTrack("TRACK-002", "微光海岸", "远山乐队", 196),
			new MusicTrack("TRACK-003", "晴天", "周杰伦", 269),
			new MusicTrack("TRACK-004", "高架落日", "北纬三十度", 205)
	);

	public MusicTrack search(String query) {
		if (query == null || query.isBlank()) {
			return TRACKS.get(0);
		}
		return TRACKS.stream()
				.filter(track -> query.contains(track.title())
						|| query.contains(track.artist()))
				.findFirst()
				.orElseGet(() -> query.contains("轻")
						? TRACKS.get(1)
						: TRACKS.get(0));
	}

	public boolean matchesCatalog(String query) {
		if (query == null || query.isBlank()) {
			return false;
		}
		return TRACKS.stream().anyMatch(track ->
				query.contains(track.title()) || query.contains(track.artist())
		);
	}

	public MusicTrack nextDifferentArtist(String currentArtist) {
		if (currentArtist == null || currentArtist.isBlank()) {
			return TRACKS.get(0);
		}
		return TRACKS.stream()
				.filter(track -> !currentArtist.equals(track.artist()))
				.findFirst()
				.orElse(TRACKS.get(0));
	}

	public DomainCard card(MusicTrack track, boolean playing) {
		return new DomainCard(
				"MUSIC",
				"车载音乐",
				playing ? "PLAYING" : "PAUSED",
				track.title() + " · " + track.artist(),
				List.of(
						new DomainCardItem("歌曲", track.title()),
						new DomainCardItem("歌手", track.artist()),
						new DomainCardItem(
								"时长",
								formatDuration(track.durationSeconds())
						),
						new DomainCardItem(
								"播放状态",
								playing ? "正在播放" : "已暂停"
						)
				)
		);
	}

	private String formatDuration(int seconds) {
		return "%d:%02d".formatted(seconds / 60, seconds % 60);
	}

	public record MusicTrack(
			String id,
			String title,
			String artist,
			int durationSeconds
	) {
	}
}
