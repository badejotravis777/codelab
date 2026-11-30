package com.codelab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

/**
 * All of CodeLab's own settings, read from {@code application.properties} (keys starting with
 * {@code codelab.}). Spring converts the text values into the right Java types for us, e.g.
 * {@code codelab.grading.compile-timeout=20s} becomes a {@link Duration} of 20 seconds.
 *
 * @param institution shown in the header and footer, e.g. "Department of Computer Science"
 * @param timeZone    used to show and enter deadlines; Nigeria is Africa/Lagos
 * @param admin       the first administrator account, created on first start
 * @param grading     limits for compiling and running student code
 */
@ConfigurationProperties(prefix = "codelab")
public record CodeLabProperties(
        @DefaultValue("CodeLab") String institution,
        @DefaultValue("Africa/Lagos") ZoneId timeZone,
        @DefaultValue Admin admin,
        @DefaultValue Grading grading) {

    /**
     * @param username      the administrator's login name
     * @param password      the first password; if empty, a random one is generated and written to the log
     * @param resetPassword when true, the existing admin gets a new one-time password at start-up
     *                      (for a forgotten password; switch it off again afterwards)
     */
    public record Admin(@DefaultValue("admin") String username, @DefaultValue("") String password,
                        @DefaultValue("false") boolean resetPassword) {
    }

    /**
     * @param workers            how many submissions are graded at the same time
     * @param memoryMb           heap memory limit for each student program
     * @param maxOutputKb        a program printing more than this is stopped
     * @param maxSourceKb        larger submissions are refused
     * @param compileTimeout     the longest compiling may take
     * @param startupAllowance   added to each time limit to cover JVM start-up
     * @param safetyScan         refuse code that uses files, network, reflection, threads, ...
     * @param limitModules       give student programs only the java.base module
     * @param javaCommand        the java launcher to use; empty means the one running CodeLab
     * @param commandPrefix      a command placed in front of java, e.g. docker run (see docs/SECURITY.md)
     * @param workDir            where temporary folders for grading go; empty means the system temp folder
     * @param submissionCooldown minimum time between two submissions by the same student
     */
    public record Grading(
            @DefaultValue("2") int workers,
            @DefaultValue("128") int memoryMb,
            @DefaultValue("64") int maxOutputKb,
            @DefaultValue("64") int maxSourceKb,
            @DefaultValue("20s") Duration compileTimeout,
            @DefaultValue("1s") Duration startupAllowance,
            @DefaultValue("true") boolean safetyScan,
            @DefaultValue("true") boolean limitModules,
            @DefaultValue("") String javaCommand,
            @DefaultValue List<String> commandPrefix,
            Path workDir,
            @DefaultValue("10s") Duration submissionCooldown) {
    }
}
