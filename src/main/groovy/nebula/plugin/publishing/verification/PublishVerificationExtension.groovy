package nebula.plugin.publishing.verification

import org.gradle.api.artifacts.ModuleIdentifier
import org.gradle.api.internal.artifacts.DefaultModuleIdentifier
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property

import javax.inject.Inject

class PublishVerificationExtension {

    Set<ModuleIdentifier> ignore = new HashSet<>()
    Set<String> ignoreGroups = new HashSet<>()

    private Property<Boolean> localRepositoryVerification

    /** Whether filesystem repository uploads automatically require verification. Defaults to true. */
    Property<Boolean> getVerifyLocalRepositories() {
        if (localRepositoryVerification == null) {
            localRepositoryVerification = objects.property(Boolean).convention(true)
        }
        return localRepositoryVerification
    }

    @Inject
    protected ObjectFactory getObjects() {
        throw new UnsupportedOperationException('ObjectFactory is provided by Gradle')
    }

    String ignore(String dependency) {
        String[] split = dependency.split(':')
        if (split.length < 2 || split.length > 3) {
           throw new IllegalArgumentException("Dependency $dependency has incorrect format." +
                   " We expect 'group:artifactId:version' or 'group:artifactId'.")
        }
        ignore << DefaultModuleIdentifier.newId(split[0], split[1])
        dependency
    }

    Map ignore(Map<String, String> dependency) {
        if (! dependency.containsKey('group') || ! dependency.containsKey('name')) {
            throw new IllegalArgumentException("Dependency $dependency has incorrect format. We expect" +
                    " group: 'group', name: 'artifactId' or group: 'group', name: 'artifactId', version: 'version'.")
        }
        ignore << DefaultModuleIdentifier.newId(dependency.group, dependency.name)
        dependency
    }

    void ignoreGroup(String groupName) {
        ignoreGroups << groupName
    }
}
