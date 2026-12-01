package nebula.plugin.publishing.verification

import nebula.plugin.publishing.BaseIntegrationTestKitSpec
import org.gradle.testkit.runner.TaskOutcome
import spock.lang.Unroll

class LocalPublicationVerificationIntegrationSpec extends BaseIntegrationTestKitSpec {
    private static final List<String> UPLOADS = [
            'publishMavenPublicationToMavenTargetRepository',
            'publishIvyPublicationToIvyTargetRepository'
    ]

    def setup() {
        settingsFile.text = "rootProject.name = 'local-publication-verification'"
        buildFile << '''
            plugins {
                id 'java-library'
                id 'maven-publish'
                id 'ivy-publish'
                id 'com.netflix.nebula.publish-verification'
            }
            group = 'test.nebula'
            version = '1.0'
            publishing {
                publications {
                    maven(MavenPublication) { from components.java }
                    ivy(IvyPublication) { from components.java }
                }
                repositories {
                    maven {
                        name = 'mavenTarget'
                        url = layout.buildDirectory.dir('maven-repo')
                    }
                    ivy {
                        name = 'ivyTarget'
                        url = layout.buildDirectory.dir('ivy-repo')
                    }
                }
            }
        '''
    }

    @Unroll
    def 'filesystem upload requires verification by default: #upload, isolated #isolated'() {
        given:
        configureIsolation(isolated)

        when:
        def result = runTasks(upload, '--dry-run')

        then:
        result.output.contains(':verifyPublicationReport SKIPPED')

        where:
        [upload, isolated] << [UPLOADS, [false, true]].combinations()
    }

    @Unroll
    def 'filesystem upload can omit automatic verification: #upload, isolated #isolated'() {
        given:
        configureIsolation(isolated)
        buildFile << 'nebulaPublishVerification.verifyLocalRepositories.set(false)'

        when:
        def result = runTasks(upload, '--configuration-cache-problems=fail')

        then:
        result.task(":$upload").outcome == TaskOutcome.SUCCESS
        result.task(':verifyPublicationReport') == null

        when:
        def reused = runTasks(upload, '--configuration-cache-problems=fail')

        then:
        reused.output.contains('Reusing configuration cache')
        reused.task(":$upload").outcome == TaskOutcome.SUCCESS
        reused.task(':verifyPublicationReport') == null

        where:
        [upload, isolated] << [UPLOADS, [false, true]].combinations()
    }

    @Unroll
    def 'local opt-out preserves explicit verification dependencies: #upload, isolated #isolated'() {
        given:
        configureIsolation(isolated)
        buildFile << """
            nebulaPublishVerification.verifyLocalRepositories.set(false)
            afterEvaluate {
                tasks.named('$upload') { dependsOn tasks.named('verifyPublicationReport') }
            }
        """

        when:
        def result = runTasks(upload, '--dry-run')

        then:
        result.output.contains(':verifyPublicationReport SKIPPED')

        where:
        [upload, isolated] << [UPLOADS, [false, true]].combinations()
    }

    @Unroll
    def 'local opt-out still gates a remote destination selected after task realization: #upload, isolated #isolated'() {
        given:
        configureIsolation(isolated)
        buildFile << """
            nebulaPublishVerification.verifyLocalRepositories.set(false)
            tasks.named('$upload').get()
            afterEvaluate {
                publishing.repositories.configureEach {
                    url = 'https://publication-verification.invalid/repository'
                }
                tasks.named('verifyPublicationReport') {
                    doFirst { throw new GradleException('Expected verification failure') }
                }
            }
        """

        when:
        def result = runTasksAndFail(upload, '--continue')

        then:
        result.output.contains('Expected verification failure')
        result.task(':verifyPublicationReport').outcome == TaskOutcome.FAILED
        result.task(":$upload") == null

        where:
        [upload, isolated] << [UPLOADS, [false, true]].combinations()
    }

    private void configureIsolation(boolean isolated) {
        new File(projectDir, 'gradle.properties') << """
            nebula.publishing.isolatedProjectsSupport=$isolated
            org.gradle.unsafe.isolated-projects=$isolated
        """.stripIndent()
    }
}
