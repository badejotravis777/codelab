package com.codelab.config;

import com.codelab.grading.Grader;
import com.codelab.grading.SandboxSettings;
import com.codelab.similarity.SimilarityDetector;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Creates the plain-Java engine objects (the grader and the copy detector) as Spring beans,
 * so that services can ask for them in their constructors.
 *
 * <p>A method marked {@code @Bean} runs once at start-up; Spring keeps the object it returns and
 * hands that same object to every class that needs one.
 */
@Configuration
public class EngineConfig {

    @Bean(destroyMethod = "close")
    public Grader grader(CodeLabProperties properties) {
        CodeLabProperties.Grading g = properties.grading();
        SandboxSettings settings = new SandboxSettings(
                g.compileTimeout(),
                g.startupAllowance(),
                g.memoryMb(),
                g.maxOutputKb() * 1024,
                g.maxSourceKb() * 1024,
                g.safetyScan(),
                g.limitModules(),
                g.javaCommand(),
                g.commandPrefix(),
                g.workDir());
        return new Grader(settings);
    }

    @Bean
    public SimilarityDetector similarityDetector() {
        return SimilarityDetector.withDefaults();
    }

    /** The current time. Using a Clock bean (instead of Instant.now()) lets tests control time. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
