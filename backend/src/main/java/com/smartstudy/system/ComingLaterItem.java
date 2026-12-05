package com.smartstudy.system;

import java.util.List;

/** One future enhancement, shown on the in-app "Coming later" page. Never presented as working. */
public record ComingLaterItem(String area, String title, String description, List<String> buildsOn) {}
