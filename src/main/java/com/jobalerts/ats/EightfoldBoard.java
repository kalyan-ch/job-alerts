package com.jobalerts.ats;

import com.jobalerts.domain.Job;
import com.jobalerts.filter.Prefilter;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Eightfold "pcsx" career sites (Microsoft, Qualcomm). Same platform as Netflix, newer API.
 * The list has no description, so each posting that passes {@link Prefilter#listingOk} costs a detail call.
 *
 * <p>Slug: {@code host/domain/query}, e.g. {@code careers.qualcomm.com/qualcomm.com/query=software engineer&location=California}.
 */
@Component
public class EightfoldBoard implements Board {
    private static final int PAGE = 10;       // fixed by the API
    private static final int MAX_JOBS = 300;
    private static final Duration GAP = Duration.ofSeconds(1);   // Microsoft 429s 2 req/s for ~30 min

    private final Http http;
    private final Prefilter filter;

    EightfoldBoard(Http http, Prefilter filter) { this.http = http; this.filter = filter; }

    @Override public boolean prefilters() { return true; }
    @Override public String name() { return "eightfold"; }

    @Override
    public List<Job> fetch(String slug) {
        var parts = slug.split("/", 3);
        if (parts.length != 3) throw new IllegalArgumentException(
                "eightfold slug must be host/domain/query, got: " + slug);
        var base = "https://" + parts[0] + "/api/pcsx/";
        var domain = "?domain=" + parts[1];
        var company = parts[1].substring(0, parts[1].indexOf('.'));

        var jobs = new ArrayList<Job>();
        for (int start = 0; start < MAX_JOBS; start += PAGE) {
            Http.pause(GAP);
            var page = http.get(base + "search" + domain + "&" + parts[2] + "&start=" + start)
                    .path("data").path("positions");
            if (start == 0 && page.isEmpty()) throw new IllegalStateException("no listings for " + slug);
            for (var p : page) {
                if (!filter.listingOk(p.path("name").asString(""), p.path("locations").toString())) continue;
                Http.pause(GAP);
                var d = http.get(base + "position_details" + domain + "&position_id=" + p.path("id").asString())
                        .path("data");
                jobs.add(new Job(
                        "ef:" + company + ":" + d.path("id").asString(),
                        company,
                        d.path("name").asString(""),
                        String.join("; ", d.path("locations").valueStream().map(l -> l.asString()).toList()),
                        d.path("publicUrl").asString(""),
                        Http.plain(d.path("jobDescription").asString("")),
                        d.has("postedTs") ? Instant.ofEpochSecond(d.path("postedTs").asLong()) : null));
            }
            if (page.size() < PAGE) break;
        }
        return jobs;
    }
}
