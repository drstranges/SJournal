package com.drprog.sjournal.utils;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Leaves a class or method out of the test coverage report: for code a test can't reach or
 * that has nothing worth testing, such as boilerplate {@code equals} / {@code hashCode}.
 * JaCoCo skips whatever is annotated with an annotation whose name contains "Generated".
 * Say why at each use.
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface ExcludeFromJacocoGeneratedReport {
    /** Why it is not tested. */
    String value();
}
