# Rules for AI coding agents
- Java 21 and Spring Boot. Layers: controller, service, repository, domain. No business rules in controllers.
- Every protected action checks role and ownership on the server.
- Every new page or action gets a test proving the wrong user is refused.
- Never commit secrets. Configuration comes from environment variables.
- Never weaken, skip or delete a test or security check to make a build pass.
- One feature per branch and pull request. Run `mvn verify` first.
- Report honestly what you ran and what you could not verify.
- Free services only, with no payment card.
