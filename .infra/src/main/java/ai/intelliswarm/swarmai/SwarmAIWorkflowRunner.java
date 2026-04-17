/*
 * SwarmAI Enterprise Examples
 * Copyright (c) 2025 IntelliSwarm.ai (BSL 1.1)
 *
 * Licensed under the Business Source License 1.1. See LICENSE file for details.
 */
package ai.intelliswarm.swarmai;

import ai.intelliswarm.swarmai.examples.enterprise.GovernedEnterpriseWorkflow;
import ai.intelliswarm.swarmai.examples.enterprise.EnterpriseSelfImprovingWorkflow;
import ai.intelliswarm.swarmai.judge.ImprovementAggregator;
import ai.intelliswarm.swarmai.judge.LLMJudge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class SwarmAIWorkflowRunner implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(SwarmAIWorkflowRunner.class);

    @Value("${swarmai.studio-keep-alive:true}")
    private boolean studioKeepAlive;

    private final ApplicationContext applicationContext;
    private final GovernedEnterpriseWorkflow governedEnterpriseWorkflow;
    private final EnterpriseSelfImprovingWorkflow enterpriseSelfImprovingWorkflow;
    private final LLMJudge judge;
    private final ImprovementAggregator aggregator;

    public SwarmAIWorkflowRunner(
            ApplicationContext applicationContext,
            GovernedEnterpriseWorkflow governedEnterpriseWorkflow,
            EnterpriseSelfImprovingWorkflow enterpriseSelfImprovingWorkflow,
            LLMJudge judge,
            ImprovementAggregator aggregator) {
        this.applicationContext = applicationContext;
        this.governedEnterpriseWorkflow = governedEnterpriseWorkflow;
        this.enterpriseSelfImprovingWorkflow = enterpriseSelfImprovingWorkflow;
        this.judge = judge;
        this.aggregator = aggregator;
    }

    @Override
    public void run(String... args) throws Exception {
        // Filter out Spring Boot args (--spring.*, --logging.*, etc.)
        java.util.List<String> filteredArgs = new java.util.ArrayList<>();
        for (String arg : args) {
            if (!arg.startsWith("--spring.") && !arg.startsWith("--logging.") && !arg.startsWith("--swarmai.")) {
                filteredArgs.add(arg);
            }
        }

        if (filteredArgs.isEmpty()) {
            showUsage();
            int exitCode = SpringApplication.exit(applicationContext, () -> 0);
            System.exit(exitCode);
            return;
        }

        String workflowType = filteredArgs.get(0).toLowerCase();
        String[] workflowArgs = filteredArgs.subList(1, filteredArgs.size()).toArray(new String[0]);

        switch (workflowType) {
            case "governed-enterprise":
                governedEnterpriseWorkflow.run(workflowArgs);
                break;
            case "enterprise-self-improving":
                enterpriseSelfImprovingWorkflow.run(workflowArgs);
                break;
            case "judge-all":
                runAllWithJudge();
                break;
            default:
                System.err.println("Unknown workflow type: " + workflowType);
                showUsage();
                System.exit(1);
        }

        // When Studio keep-alive is enabled, keep the server alive so users can inspect results
        if (studioKeepAlive) {
            logger.info("");
            logger.info("==========================================================");
            logger.info("  SwarmAI Studio is running at: http://localhost:8080/studio");
            logger.info("  Workflow complete. Inspect results in the Studio UI.");
            logger.info("  Press Ctrl+C to stop the server.");
            logger.info("==========================================================");
            logger.info("");
            Thread.currentThread().join();
        } else {
            logger.info("Workflow complete. Shutting down.");
            int exitCode = SpringApplication.exit(applicationContext, () -> 0);
            System.exit(exitCode);
        }
    }

    /**
     * Runs all enterprise workflows sequentially with LLM judge evaluation.
     */
    private void runAllWithJudge() {
        judge.getConfig().setEnabled(true);
        if (!judge.isAvailable()) {
            logger.error("LLM Judge is not available. Set OPENAI_API_KEY (or ANTHROPIC_API_KEY) " +
                    "in your .env or environment, then re-run `judge-all`.");
            System.exit(1);
        }

        Map<String, Runnable> workflows = new LinkedHashMap<>();
        workflows.put("governed-enterprise", () -> tryRun("governed-enterprise", () -> governedEnterpriseWorkflow.run()));
        workflows.put("enterprise-self-improving", () -> tryRun("enterprise-self-improving", () -> enterpriseSelfImprovingWorkflow.run()));

        logger.info("\n" + "=".repeat(80));
        logger.info("JUDGE-ALL: Running {} enterprise workflows with LLM evaluation", workflows.size());
        logger.info("Judge: {} ({})", judge.isAvailable() ? "ENABLED" : "DISABLED", "OpenAI/Anthropic");
        logger.info("=".repeat(80));

        int passed = 0, failed = 0, total = workflows.size();
        for (Map.Entry<String, Runnable> entry : workflows.entrySet()) {
            String name = entry.getKey();
            logger.info("\n>>> [{}/{}] Running: {}", passed + failed + 1, total, name);
            try {
                entry.getValue().run();
                passed++;
                logger.info("<<< {} DONE", name);
            } catch (Exception e) {
                failed++;
                logger.error("<<< {} FAILED: {}", name, e.getMessage());
            }
        }

        logger.info("\n" + "=".repeat(80));
        logger.info("JUDGE-ALL COMPLETE: {}/{} passed, {}/{} failed", passed, total, failed, total);
        logger.info("Results saved in each example's judge-results/ directory");
        logger.info("=".repeat(80));

        // Aggregate findings
        try {
            logger.info("\n" + "=".repeat(80));
            logger.info("AGGREGATING improvements for submission to intelliswarm.ai");
            logger.info("=".repeat(80));

            boolean autoSubmit = Boolean.parseBoolean(
                    System.getenv().getOrDefault("SWARMAI_AUTO_SUBMIT", "false"));
            java.nio.file.Path examplesRoot = java.nio.file.Paths.get(
                    System.getProperty("user.dir"));

            java.nio.file.Path output = aggregator.aggregate(examplesRoot, autoSubmit);
            if (output != null) {
                logger.info("Improvements file: {}", output);
                if (!autoSubmit) {
                    logger.info("To auto-submit on next run, set: SWARMAI_AUTO_SUBMIT=true");
                }
            }
        } catch (Exception e) {
            logger.error("Aggregation failed: {}", e.getMessage(), e);
        }
    }

    private void tryRun(String name, ThrowingRunnable runnable) {
        try {
            runnable.run();
        } catch (Exception e) {
            throw new RuntimeException("Workflow " + name + " failed: " + e.getMessage(), e);
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private void showUsage() {
        System.out.println("SwarmAI Enterprise Examples");
        System.out.println("==========================");
        System.out.println();
        System.out.println("Usage: java -jar swarmai-examples-enterprise.jar <workflow-type> [options]");
        System.out.println();
        System.out.println("Enterprise workflows:");
        System.out.println("  governed-enterprise [TOPIC] [TENANT]  - Governance gates + budget tracking + multi-tenancy");
        System.out.println("  enterprise-self-improving [QUERY] [N] - Self-improving workflow with enterprise governance");
        System.out.println();
        System.out.println("LLM Judge evaluation:");
        System.out.println("  judge-all                             - Run ALL enterprise examples with LLM-as-Judge evaluation");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  java -jar swarmai-examples-enterprise.jar governed-enterprise \"AI agents in enterprise\"");
        System.out.println("  java -jar swarmai-examples-enterprise.jar enterprise-self-improving \"Compare top 5 AI coding assistants\"");
        System.out.println();
        System.out.println("For free Apache-licensed examples, see: https://github.com/intelliswarm-ai/swarm-ai-examples");
        System.out.println();
    }
}
