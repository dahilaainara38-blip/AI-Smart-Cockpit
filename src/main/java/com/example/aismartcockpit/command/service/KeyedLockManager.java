package com.example.aismartcockpit.command.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@Component
public class KeyedLockManager {

	private final ConcurrentHashMap<String, LockReference> locks =
			new ConcurrentHashMap<>();

	public <T> T withLock(String key, Supplier<T> action) {
		LockReference reference = locks.compute(key, (ignored, current) -> {
			LockReference result = current == null
					? new LockReference()
					: current;
			result.users++;
			return result;
		});

		reference.lock.lock();
		try {
			return action.get();
		}
		finally {
			reference.lock.unlock();
			locks.compute(key, (ignored, current) -> {
				if (current != reference) {
					return current;
				}
				current.users--;
				return current.users == 0 ? null : current;
			});
		}
	}

	private static final class LockReference {

		private final ReentrantLock lock = new ReentrantLock();
		private int users;
	}
}
