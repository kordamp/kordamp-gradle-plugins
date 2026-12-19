/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright 2018-2025 Andres Almiray.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.kordamp.gradle.plugin.smoke

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import spock.lang.Shared
import spock.lang.Specification
import spock.lang.Unroll

import static org.kordamp.gradle.plugin.smoke.SupportedGradleVersion.GRADLE8
import static org.kordamp.gradle.plugin.smoke.SupportedGradleVersion.GRADLE9

/**
 * Applies every project plugin to an empty Java/Groovy project and lists all tasks,
 * which forces plugin application, task creation and basic configuration.
 */
@Unroll
class PluginSmokeSpec extends Specification {
    @Shared
    File root

    def setupSpec() {
        root = File.createTempDir('kordamp-smoke', '')
        root.deleteOnExit()
    }

    def "Plugin [#pluginId] works with #gradleVersion"() {
        given:
        File dir = new File(root, "${pluginId}-${gradleVersion.name()}")
        dir.mkdirs()
        boolean settingsPlugin = pluginId in SETTINGS_PLUGINS
        new File(dir, 'settings.gradle').text = settingsPlugin ?
            "plugins { id '${pluginId}' }\nrootProject.name = 'smoke'\n" :
            "rootProject.name = 'smoke'\n"
        new File(dir, 'build.gradle').text = settingsPlugin ? "// nothing to configure\n" : """
            plugins {
                id 'java-library'
                id 'groovy'
                id 'maven-publish'
                id '${pluginId}'
            }

            ${pluginId in NO_CONFIG_PLUGINS ? '' : """
            config {
                info {
                    description = 'Smoke test'
                    vendor = 'Smoke'
                    organization {
                        name = 'Smoke'
                        url = 'https://example.com'
                    }
                    links {
                        website = 'https://example.com/smoke'
                    }
                    scm {
                        url = 'https://example.com/smoke.git'
                    }
                    people {
                        person {
                            id = 'smoke'
                            name = 'Smoke'
                            roles = ['developer']
                        }
                    }
                }
                licensing {
                    licenses {
                        license {
                            id = 'Apache-2.0'
                        }
                    }
                }
                ${pluginId.endsWith('.sonar') ? """
                quality {
                    sonar {
                        organization = 'smoke'
                        login = 'smoke'
                    }
                }""" : ''}
            }
            """}
        """

        when:
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath(classpath(pluginId))
            .withProjectDir(dir)
            .withArguments('tasks', '--all', '--stacktrace', '--warning-mode', 'all')
            .forwardOutput()
            .build()

        then:
        result.output.contains('BUILD SUCCESSFUL')

        where:
        [pluginId, gradleVersion] << [PLUGIN_IDS, [GRADLE8, GRADLE9]].combinations()
    }

    def "Plugin publishing metadata is configured with #gradleVersion"() {
        given:
        File dir = new File(root, "plugin-publishing-${gradleVersion.name()}")
        dir.mkdirs()
        new File(dir, 'settings.gradle').text = "rootProject.name = 'smoke'\n"
        new File(dir, 'build.gradle').text = """
            plugins {
                id 'java-library'
                id 'maven-publish'
                id 'org.kordamp.gradle.plugin'
            }

            group = 'com.example'
            version = '1.0.0'

            config {
                info {
                    description = 'Smoke test'
                    vendor = 'Smoke'
                    tags = ['smoke', 'test']
                    organization {
                        name = 'Smoke'
                        url = 'https://example.com'
                    }
                    links {
                        website = 'https://example.com/smoke'
                    }
                    scm {
                        url = 'https://example.com/smoke.git'
                    }
                    people {
                        person {
                            id = 'smoke'
                            name = 'Smoke'
                            roles = ['developer']
                        }
                    }
                }
                licensing {
                    licenses {
                        license {
                            id = 'Apache-2.0'
                        }
                    }
                }
                plugins {
                    plugin {
                        name                = 'sample'
                        id                  = 'com.example.sample'
                        implementationClass = 'com.example.SamplePlugin'
                    }
                }
            }
        """

        when:
        BuildResult tasks = runner(dir, gradleVersion, 'tasks', '--all').build()
        BuildResult pom = runner(dir, gradleVersion, 'generatePomFileForSamplePluginMarkerMavenPublication').build()
        File markerPom = new File(dir, 'build/publications/samplePluginMarkerMaven/pom-default.xml')

        then:
        tasks.output.contains('publishPlugins')
        pom.output.contains('BUILD SUCCESSFUL')
        markerPom.exists()
        markerPom.text.contains('com.example.sample')

        where:
        gradleVersion << [GRADLE8, GRADLE9]
    }

    def "Publication exposes javadoc, groovydoc and sources variants with #gradleVersion"() {
        given:
        File dir = new File(root, "variants-${gradleVersion.name()}")
        dir.mkdirs()
        new File(dir, 'settings.gradle').text = "rootProject.name = 'smoke'\n"
        new File(dir, 'build.gradle').text = """
            plugins {
                id 'java-library'
                id 'groovy'
                id 'maven-publish'
                id 'org.kordamp.gradle.plugin'
                id 'org.kordamp.gradle.javadoc'
                id 'org.kordamp.gradle.groovydoc'
                id 'org.kordamp.gradle.source-jar'
            }

            group = 'com.example'
            version = '1.0.0'

            config {
                info {
                    description = 'Smoke test'
                    vendor = 'Smoke'
                    tags = ['smoke', 'test']
                    organization {
                        name = 'Smoke'
                        url = 'https://example.com'
                    }
                    links {
                        website = 'https://example.com/smoke'
                    }
                    scm {
                        url = 'https://example.com/smoke.git'
                    }
                    people {
                        person {
                            id = 'smoke'
                            name = 'Smoke'
                            roles = ['developer']
                        }
                    }
                }
                licensing {
                    licenses {
                        license {
                            id = 'Apache-2.0'
                        }
                    }
                }
                plugins {
                    plugin {
                        name                = 'sample'
                        id                  = 'com.example.sample'
                        implementationClass = 'com.example.SamplePlugin'
                    }
                }
            }
        """

        when:
        BuildResult result = runnerFor(VARIANT_PLUGINS, dir, gradleVersion, 'generateMetadataFileForPluginMavenPublication').build()
        File module = new File(dir, 'build/publications/pluginMaven/module.json')

        then:
        result.output.contains('BUILD SUCCESSFUL')
        !result.output.contains('Gradle Module Metadata is modified')
        module.exists()
        module.text.contains('sourcesElements')
        module.text.contains('javadocElements')

        where:
        gradleVersion << [GRADLE8, GRADLE9]
    }

    private static GradleRunner runner(File dir, SupportedGradleVersion gradleVersion, String... args) {
        runnerFor(['org.kordamp.gradle.plugin'], dir, gradleVersion, args)
    }

    private static GradleRunner runnerFor(List<String> pluginIds, File dir, SupportedGradleVersion gradleVersion, String... args) {
        List<File> files = pluginIds.collectMany { classpath(it) }.unique()
        GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath(files)
            .withProjectDir(dir)
            .withArguments((args as List<String>) + ['--stacktrace', '--warning-mode', 'all'])
            .forwardOutput()
    }

    private static List<File> classpath(String pluginId) {
        String shortId = pluginId - 'org.kordamp.gradle.'
        String module = (MODULE_OVERRIDES[shortId] ?: shortId) + '-gradle-plugin'
        new File(System.getProperty('smoke.classpaths.dir'), "${module}.txt").text
            .split(File.pathSeparator).collect { new File(it) }
    }

    static final List<String> VARIANT_PLUGINS = [
        'org.kordamp.gradle.plugin', 'org.kordamp.gradle.javadoc',
        'org.kordamp.gradle.groovydoc', 'org.kordamp.gradle.source-jar'
    ]

    // plugin ids whose module name differs from the id
    static final Map<String, String> MODULE_OVERRIDES = [
        'build-info'      : 'buildinfo',
        'functional-test' : 'functionaltest',
        'integration-test': 'integrationtest',
        'source-jar'      : 'source',
        'source-stats'    : 'sourcestats'
    ]

    // plugins that do not provide the config {} DSL
    static final List<String> NO_CONFIG_PLUGINS = [
        'org.kordamp.gradle.echo',
        'org.kordamp.gradle.profiles'
    ]

    // applied in settings.gradle instead of build.gradle
    static final List<String> SETTINGS_PLUGINS = [
        'org.kordamp.gradle.insight',
        'org.kordamp.gradle.properties'
    ]

    // org.kordamp.gradle.settings is covered by the settings plugin's own integration tests
    static final List<String> PLUGIN_IDS = [
        'base', 'bom', 'build-info', 'checkstyle', 'codenarc', 'coveralls', 'echo', 'errorprone',
        'functional-test', 'groovy-project', 'groovydoc', 'guide', 'insight', 'integration-test',
        'jacoco', 'jar', 'java-project', 'javadoc', 'licensing', 'minpom', 'plugin', 'pmd',
        'profiles', 'project', 'properties', 'publishing', 'reproducible', 'sonar', 'source-jar',
        'source-stats', 'spotbugs', 'testing'
    ].collect { "org.kordamp.gradle.${it}".toString() }
}
