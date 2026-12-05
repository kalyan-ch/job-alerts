package com.jobalerts.ats;

import com.jobalerts.domain.Job;

import java.util.List;

/** One ATS provider. Add a board by adding an implementation — nothing else changes. */
public interface Board {
    /** Matches the `board:` value in companies.yml. */
    String name();

    List<Job> fetch(String slug);

    /** True when fetch drops jobs via {@code listingOk} before returning, so 0 jobs is normal, not a dead slug.
     *  Such boards throw on an empty raw listing instead. */
    default boolean prefilters() { return false; }
}
