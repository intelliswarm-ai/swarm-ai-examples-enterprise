# SwarmAI Enterprise Examples

**License: Business Source License 1.1 (BSL 1.1)**

These examples showcase enterprise features of the SwarmAI framework -- multi-tenancy, governance approval gates, budget tracking, and tenant-scoped resource quotas -- that require the `swarmai-enterprise` module licensed under BSL 1.1.

## Examples

### 1. Governed Enterprise Workflow (`enterprise-governance-spi-hooks`)

Demonstrates three enterprise capabilities that differentiate SwarmAI from personal AI assistants:

- **Multi-tenancy** -- Each team runs in an isolated tenant context with resource quotas (max concurrent workflows, max tokens). Memory and knowledge are automatically scoped per tenant.
- **Budget tracking** -- Every LLM call's token usage is tracked in real-time. A cost budget (USD) and token budget can be set per workflow, with WARN or HARD_STOP enforcement.
- **Governance gates** -- Human-in-the-loop approval checkpoints pause the workflow at configured points. An external system (REST API, Studio UI) approves or rejects, and the workflow resumes.

```bash
./run.sh governed-enterprise "AI agents in enterprise software"
./run.sh governed-enterprise "AI agents in enterprise" acme-research
```

### 2. Enterprise Self-Improving Workflow (`enterprise-self-improving-with-governance`)

The same dynamic, self-improving workflow as the open-source self-improving example, but wrapped with full enterprise governance:

- **Self-improving process** -- LLM plans agents, generates skills at runtime, and iterates until convergence.
- **Multi-tenancy + budget + governance** -- All enterprise layers (tenant quotas, cost caps, approval gates) wrap the self-improving loop.
- **Cross-run learning** -- Persistent memory enables knowledge accumulation across workflow executions.

```bash
./run.sh enterprise-self-improving "Compare top 5 AI coding assistants for enterprise Java development"
./run.sh enterprise-self-improving "Analyze cloud providers AWS vs Azure vs GCP"
```

## Free Examples

For Apache 2.0 licensed examples (30+ workflows covering tool calling, agent handoff, RAG, streaming, multi-agent debate, and more), see the open-source repository:

**[swarm-ai-examples](https://github.com/intelliswarm-ai/swarm-ai-examples)** (Apache 2.0)

## Prerequisites

- Java 21+
- Maven 3.9+
- Ollama running locally (default) or an OpenAI API key

## Setup: GitHub Packages Authentication

The `swarmai-enterprise` and `swarmai-studio` modules are published to GitHub Packages. You need a GitHub personal access token (PAT) with `read:packages` scope to download them.

### 1. Create a GitHub PAT

Go to [GitHub Settings > Developer settings > Personal access tokens](https://github.com/settings/tokens) and create a token with `read:packages` scope.

### 2. Configure Maven

Add the following to your `~/.m2/settings.xml`:

```xml
<settings>
  <servers>
    <server>
      <id>github-swarmai</id>
      <username>YOUR_GITHUB_USERNAME</username>
      <password>YOUR_GITHUB_PAT</password>
    </server>
  </servers>
</settings>
```

### 3. Build and Run

```bash
# Build the project
mvn clean package -DskipTests

# Run an example
./run.sh governed-enterprise "AI agents in enterprise"
```

## Running with Different LLM Providers

```bash
# Default: Ollama (local, no API key needed)
./run.sh governed-enterprise "AI agents"

# OpenAI (requires OPENAI_API_KEY)
SPRING_PROFILES_ACTIVE=openai ./run.sh governed-enterprise "AI agents"

# OpenAI o3-mini
SPRING_PROFILES_ACTIVE=openai-o3 ./run.sh governed-enterprise "AI agents"
```
