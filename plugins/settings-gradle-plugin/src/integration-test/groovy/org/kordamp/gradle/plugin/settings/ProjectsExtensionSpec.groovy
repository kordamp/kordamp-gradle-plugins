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
package org.kordamp.gradle.plugin.settings

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import spock.lang.Specification
import spock.lang.Unroll

import static org.kordamp.gradle.plugin.settings.SupportedGradleVersion.GRADLE8
import static org.kordamp.gradle.plugin.settings.SupportedGradleVersion.GRADLE9

@Unroll
class ProjectsExtensionSpec extends Specification {
    @Rule
    TemporaryFolder testProjectDir = new TemporaryFolder()

    File settingsFile

    def setup() {
        settingsFile = testProjectDir.newFile('settings.gradle')
        settingsFile << """
            plugins {
                id 'org.kordamp.gradle.settings'
            }
            rootProject.name = 'test'
        """
    }

    def "Verify two-level layout [#index] [#gradleVersion]"() {
        given:
        File docs = testProjectDir.newFolder('docs')
        File subprojects = testProjectDir.newFolder('subprojects')
        // guide
        createProject(docs, 'guide', naming, kotlin)
        // projects
        createProject(subprojects, 'project1', naming, kotlin)
        createProject(subprojects, 'project2', naming, kotlin)
        createProject(subprojects, 'project3', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'two-level'
                directories = ['docs', 'subprojects']
                enforceNamingConvention = $naming
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |\\--- Project ':project3'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify two-level layout with explicit inclusions [#index] [#gradleVersion]"() {
        given:
        File docs = testProjectDir.newFolder('docs')
        File subprojects = testProjectDir.newFolder('subprojects')
        // guide
        createProject(docs, 'guide', naming, kotlin)
        // projects
        createProject(subprojects, 'project1', naming, kotlin)
        createProject(subprojects, 'project2', naming, kotlin)
        createProject(subprojects, 'project3', naming, kotlin)
        createBuildFile(testProjectDir.newFolder('project4'), 'project4', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'two-level'
                directories = ['docs', 'subprojects']
                enforceNamingConvention = $naming
                includeProject('project4')
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |+--- Project ':project3'
            |\\--- Project ':project4'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify two-level layout with prefix [#index] [#gradleVersion]"() {
        given:
        File docs = testProjectDir.newFolder('docs')
        File subprojects = testProjectDir.newFolder('subprojects')
        // guide
        createProject(docs, 'guide', naming, kotlin)
        // projects
        createProject(subprojects, 'sub-project1', naming, kotlin)
        createProject(subprojects, 'sub-project2', naming, kotlin)
        createProject(subprojects, 'sub-project3', naming, kotlin)
        createBuildFile(testProjectDir.newFolder('project4'), 'project4', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'two-level'
                directories = ['docs']
                directories('subprojects': 'sub-')
                enforceNamingConvention = $naming
                includeProject('project4')
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project4'
            |+--- Project ':sub-project1'
            |+--- Project ':sub-project2'
            |\\--- Project ':sub-project3'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify standard layout [#index] [#gradleVersion]"() {
        given:
        // guide
        createBuildFile(testProjectDir.newFolder('guide'), 'guide', naming, kotlin)
        // projects
        createBuildFile(testProjectDir.newFolder('project1'), 'project1', naming, kotlin)
        createBuildFile(testProjectDir.newFolder('project2'), 'project2', naming, kotlin)
        createBuildFile(testProjectDir.newFolder('project3'), 'project3', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'standard'
                enforceNamingConvention = $naming
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |\\--- Project ':project3'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify standard layout with explicit inclusions [#index] [#gradleVersion]"() {
        given:
        // guide
        createBuildFile(testProjectDir.newFolder('guide'), 'guide', naming, kotlin)
        // projects
        createBuildFile(testProjectDir.newFolder('project1'), 'project1', naming, kotlin)
        createBuildFile(testProjectDir.newFolder('project2'), 'project2', naming, kotlin)
        createBuildFile(testProjectDir.newFolder('project3'), 'project3', naming, kotlin)
        File subprojects = testProjectDir.newFolder('subprojects')
        createProject(subprojects, 'project4', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'standard'
                enforceNamingConvention = $naming
                includeProjects('subprojects')
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |+--- Project ':project3'
            |\\--- Project ':project4'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify multi-level layout [#index] [#gradleVersion]"() {
        given:
        // guide
        createBuildFile(testProjectDir.newFolder('guide'), 'guide', naming, kotlin)
        // projects
        File subprojects = testProjectDir.newFolder('subprojects')
        // projects
        createProject(subprojects, 'project1', naming, kotlin)
        createProject(subprojects, 'project2', naming, kotlin)
        createProject(subprojects, 'project3', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'multi-level'
                enforceNamingConvention = $naming
                directories = [
                    'guide',
                    'subprojects/project1',
                    'subprojects/project2',
                    'subprojects/project3'
                ]
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |\\--- Project ':project3'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify multi-level layout with explicit inclusions [#index] [#gradleVersion]"() {
        given:
        // guide
        createBuildFile(testProjectDir.newFolder('guide'), 'guide', naming, kotlin)
        // projects
        File subprojects = testProjectDir.newFolder('subprojects')
        // projects
        createProject(subprojects, 'project1', naming, kotlin)
        createProject(subprojects, 'project2', naming, kotlin)
        createProject(subprojects, 'project3', naming, kotlin)
        createBuildFile(testProjectDir.newFolder('project4'), 'project4', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'multi-level'
                enforceNamingConvention = $naming
                directories = [
                    'guide',
                    'subprojects/project1',
                    'subprojects/project2',
                    'subprojects/project3'
                ]
                includeProject('project4')
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |+--- Project ':project3'
            |\\--- Project ':project4'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify multi-level layout with autodiscovery [#index] [#gradleVersion]"() {
        given:
        testProjectDir.newFolder('build')
        testProjectDir.newFolder('gradle')
        testProjectDir.newFolder('buildSrc')
        testProjectDir.newFolder('.hidden')
        // guide
        createBuildFile(testProjectDir.newFolder('guide'), 'guide', naming, kotlin)
        // projects
        File subprojects = testProjectDir.newFolder('subprojects')
        File plugins = testProjectDir.newFolder('plugins')
        File plugindir = new File(plugins, 'plugin')
        plugindir.mkdirs()
        createBuildFile(plugindir, 'random-plugin', true, kotlin)
        // projects
        createProject(subprojects, 'project1', naming, kotlin)
        createProject(subprojects, 'project2', naming, kotlin)
        createProject(subprojects, 'project3', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'multi-level'
                enforceNamingConvention = $naming
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |\\--- Project ':project3'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify explicit layout [#index] [#gradleVersion]"() {
        given:
        // guide
        createBuildFile(testProjectDir.newFolder('guide'), 'guide', naming, kotlin)
        // projects
        File subprojects = testProjectDir.newFolder('subprojects')
        // projects
        createProject(subprojects, 'project1', naming, kotlin)
        createProject(subprojects, 'project2', naming, kotlin)
        createProject(subprojects, 'project3', naming, kotlin)

        when:
        settingsFile << """
            projects {
                layout = 'explicit'
                enforceNamingConvention = $naming
                includeProject('guide')
                includeProjects('subprojects')
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':guide'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |\\--- Project ':project3'
        """)

        where:
        index | naming | kotlin | gradleVersion
        1 | false | false | GRADLE8
        2 | false | false | GRADLE9
        3 | true | false | GRADLE8
        4 | true | false | GRADLE9
        5 | false | true | GRADLE8
        6 | false | true | GRADLE9
        7 | true | true | GRADLE8
        8 | true | true | GRADLE9
    }

    def "Verify add filename transformation layout [#index] [#gradleVersion]"() {
        given:
        File subprojects = testProjectDir.newFolder('subprojects')
        // projects
        createProject(subprojects, 'project1', prefix, suffix)
        createProject(subprojects, 'project2', prefix, suffix)
        createProject(subprojects, 'project3', prefix, suffix)

        when:
        settingsFile << """
            projects {
                layout = 'two-level'
                directories = ['docs', 'subprojects']
                enforceNamingConvention = true
                fileNameTransformation = 'add'
                prefix = "$prefix"
                suffix = "$suffix"
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':project1'
            |+--- Project ':project2'
            |\\--- Project ':project3'
        """)

        where:
        index | prefix | suffix | gradleVersion
        1 | '' | '' | GRADLE8
        2 | '' | '' | GRADLE9
        3 | 'p-' | '' | GRADLE8
        4 | 'p-' | '' | GRADLE9
        5 | '' | '-s' | GRADLE8
        6 | '' | '-s' | GRADLE9
        7 | 'p-' | '-s' | GRADLE8
        8 | 'p-' | '-s' | GRADLE9
    }

    def "Verify remove filename transformation layout [#index] [#gradleVersion]"() {
        given:
        File subprojects = testProjectDir.newFolder('subprojects')
        // projects
        createProject(subprojects, prefix + 'project1' + suffix, 'project1')
        createProject(subprojects, prefix + 'project2' + suffix, 'project2')
        createProject(subprojects, prefix + 'project3' + suffix, 'project3')

        when:
        settingsFile << """
            projects {
                layout = 'two-level'
                directories = ['docs', 'subprojects']
                enforceNamingConvention = true
                fileNameTransformation = 'remove'
                prefix = "$prefix"
                suffix = "$suffix"
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':${prefix}project1${suffix}'
            |+--- Project ':${prefix}project2${suffix}'
            |\\--- Project ':${prefix}project3${suffix}'
        """)

        where:
        index | prefix | suffix | gradleVersion
        1 | '' | '' | GRADLE8
        2 | '' | '' | GRADLE9
        3 | 'p-' | '' | GRADLE8
        4 | 'p-' | '' | GRADLE9
        5 | '' | '-s' | GRADLE8
        6 | '' | '-s' | GRADLE9
        7 | 'p-' | '-s' | GRADLE8
        8 | 'p-' | '-s' | GRADLE9
    }

    def "Verify exclude project2 [#index] [#gradleVersion]"() {
        given:
        File subprojects = testProjectDir.newFolder('subprojects')
        createProject(subprojects, 'project1', false, false)
        createProject(subprojects, 'project2', false, false)
        createProject(subprojects, 'project3', false, false)

        when:
        settingsFile << """
            projects {
                layout = 'explicit'
                enforceNamingConvention = false
                includeProjects('subprojects').exclude("${exclusion}")
            }
        """
        BuildResult result = GradleRunner.create()
            .withGradleVersion(gradleVersion.version)
            .withPluginClasspath()
            .withProjectDir(testProjectDir.root)
            .withArguments('projects')
            .build()

        then:
        verifyOutput(result, """
            |Root project 'test'
            |+--- Project ':project1'
            |\\--- Project ':project3'
        """)

        where:
        index | exclusion | gradleVersion
        1 | 'project2' | GRADLE8
        2 | 'project2' | GRADLE9
        3 | '**/project2' | GRADLE8
        4 | '**/project2' | GRADLE9
        5 | '**/*t2' | GRADLE8
        6 | '**/*t2' | GRADLE9
    }

    private void verifyOutput(BuildResult result, String input) {
        String output = result.output.normalize()
        String expected = input.stripMargin('|').trim()
        assert output.contains(expected)
    }

    private void createProject(File parentDir, String filename, boolean naming, boolean kotlin) {
        File projectDir = new File(parentDir, filename)
        projectDir.mkdirs()
        createBuildFile(projectDir, filename, naming, kotlin)
    }

    private void createProject(File parentDir, String filename, String prefix, String suffix) {
        File projectDir = new File(parentDir, filename)
        projectDir.mkdirs()
        createBuildFile(projectDir, filename, prefix, suffix)
    }

    private void createProject(File parentDir, String projectDirName, String filename) {
        File projectDir = new File(parentDir, projectDirName)
        projectDir.mkdirs()
        createBuildFile(projectDir, filename, '', '')
    }

    private void createBuildFile(File projectDir, String filename, boolean naming, boolean kotlin) {
        File buildFile = new File(projectDir, (naming ? filename : 'build') + '.gradle' + (kotlin ? '.kts' : ''))
        buildFile.createNewFile()
    }

    private void createBuildFile(File projectDir, String filename, String prefix, String suffix) {
        File buildFile = new File(projectDir, prefix + filename + suffix + '.gradle')
        buildFile.createNewFile()
        println buildFile.absolutePath
    }
}
