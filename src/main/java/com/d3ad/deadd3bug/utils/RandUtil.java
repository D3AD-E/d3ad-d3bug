package com.d3ad.deadd3bug.utils;

import java.util.UUID;

import org.apache.commons.codec.digest.DigestUtils;

public class RandUtil {
	public static String str(String in) {
		return DigestUtils.md5Hex(in);
	}
	
	public static String str() {
		return str(UUID.randomUUID().toString());
	}
}
