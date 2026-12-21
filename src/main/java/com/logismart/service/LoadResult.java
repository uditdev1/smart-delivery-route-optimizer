package com.logismart.service;

import com.logismart.model.ValidationIssue;
import java.util.ArrayList;
import java.util.List;

/** Rows that were read correctly, plus the problems found in the rows that were rejected. */
public final class LoadResult<T> {
    public final List<T> items = new ArrayList<T>();
    public final List<ValidationIssue> issues = new ArrayList<ValidationIssue>();
}
