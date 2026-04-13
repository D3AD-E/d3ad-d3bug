package com.d3ad.deadd3bug.utils;

import java.util.UUID;

public class RandUtil {
	public static String str(String in) {
		return in.replace("-", "");
	}
	
	public static String str() {
		return str(UUID.randomUUID().toString());
	}
}
