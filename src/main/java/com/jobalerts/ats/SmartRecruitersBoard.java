package com.jobalerts.ats;

import com.jobalerts.domain.Job;
import com.jobalerts.filter.Prefilter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * SmartRecruiters public posting API (ServiceNow, Canva). The list has no description, so postings
 * passing {@link Prefilter#listingOk} cost one detail call each.
 *
 * <p>Slug: {@code Company/query}, e.g. {@code ServiceNow/q=software engineer&country=us}. Company is case-sensitive.
 */
@Component
public class SmartRecruitersBoard implements Board {
    private static final int PAGE = 100;      // API max
    private static final int MAX_JOBS = 500;

    private final Http http;
    private final Prefilter filter;

    SmartRecruitersBoard(Http http, Prefilter filter) { this.http = http; this.filter = filter; }

    @Override public boolean prefilters() { return true; }
    @Override public String name() { return "smartrecruiters"; }

    @Override
    public List<Job> fetch(String slug) {
        var parts = slug.split("/", 2);
        var company = parts[0];
        var query = parts.length > 1 ? "&" + parts[1] : "";
        var base = "https://api.smartrecruiters.com/v1/companies/" + company + "/postings";

        var jobs = new ArrayList<Job>();
        for (int offset = 0; offset < MAX_JOBS; offset += PAGE) {
            var page = http.get(base + "?limit=" + PAGE + "&offset=" + offset + query).path("content");
            if (offset == 0 && page.isEmpty()) throw new IllegalStateException("no listings for " + slug);
            for (var p : page) {
                var loc = p.path("location").path("fullLocation").asString("")
                        + (p.path("location").path("remote").asBoolean() ? " Remote" : "");
                if (!filter.listingOk(p.path("name").asString(""), loc)) continue;
                var d = http.get(base + "/" + p.path("id").asString());
                var s = d.path("jobAd").path("sections");
                jobs.add(new Job(
                        "sr:" + company.toLowerCase() + ":" + d.path("id").asString(),
                        company.toLowerCase(),
                        d.path("name").asString(""),
                        loc,
                        d.path("postingUrl").asString(""),
                        Http.plain(s.path("jobDescription").path("text").asString("") + " "
                                + s.path("qualifications").path("text").asString("") + " "
                                + s.path("additionalInformation").path("text").asString("")),
                        Http.instant(d.path("releasedDate").asString(""))));
            }
            if (page.size() < PAGE) break;
        }
        return jobs;
    }
}
