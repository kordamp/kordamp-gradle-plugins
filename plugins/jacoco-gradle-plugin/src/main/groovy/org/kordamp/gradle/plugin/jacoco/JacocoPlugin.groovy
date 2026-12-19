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
package org.kordamp.gradle.plugin.jacoco

import groovy.transform.CompileDynamic
import groovy.transform.CompileStatic
import org.gradle.api.Action
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.execution.TaskExecutionGraph
import org.gradle.api.file.FileCollection
import org.gradle.api.plugins.AppliedPlugin
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.testing.jacoco.plugins.JacocoPluginExtension
import org.gradle.testing.jacoco.tasks.JacocoReport
import org.gradle.testing.jacoco.tasks.JacocoReportsContainer
import org.kordamp.gradle.annotations.DependsOn
import org.kordamp.gradle.listener.AllProjectsEvaluatedListener
import org.kordamp.gradle.listener.ProjectEvaluatedListener
import org.kordamp.gradle.listener.TaskGraphReadyListener
import org.kordamp.gradle.plugin.AbstractKordampPlugin
import org.kordamp.gradle.plugin.base.BasePlugin
import org.kordamp.gradle.plugin.base.ProjectConfigurationExtension
import org.kordamp.gradle.plugin.base.plugins.Jacoco
import org.kordamp.gradle.plugin.base.plugins.Testing
import org.kordamp.gradle.util.PluginUtils
import org.kordamp.gradle.util.StringUtils

import javax.inject.Named

import static org.kordamp.gradle.listener.ProjectEvaluationListenerManager.addAllProjectsEvaluatedListener
import static org.kordamp.gradle.listener.ProjectEvaluationListenerManager.addProjectEvaluatedListener
import static org.kordamp.gradle.listener.ProjectEvaluationListenerManager.addTaskGraphReadyListener
import static org.kordamp.gradle.plugin.base.BasePlugin.isRootProject
import static org.kordamp.gradle.util.PluginUtils.resolveConfig

/**
 *
 * @author Andres Almiray
 * @since 0.2.0
 */
@CompileStatic
class JacocoPlugin extends AbstractKordampPlugin {
    static final String AGGREGATE_JACOCO_REPORT_TASK_NAME = 'aggregateJacocoReport'

    Project project

    JacocoPlugin() {
        super(Jacoco.PLUGIN_ID)
    }

    void apply(Project project) {
        this.project = project

        configureProject(project)
        if (isRootProject(project)) {
            configureRootProject(project)
            project.childProjects.values().each {
                it.pluginManager.apply(JacocoPlugin)
            }
        }
    }

    static void applyIfMissing(Project project) {
        if (!project.plugins.findPlugin(JacocoPlugin)) {
            project.pluginManager.apply(JacocoPlugin)
        }
    }

    private void configureProject(Project project) {
        if (hasBeenVisited(project)) {
            return
        }
        setVisited(project, true)

        BasePlugin.applyIfMissing(project)
        project.pluginManager.apply(org.gradle.testing.jacoco.plugins.JacocoPlugin)

        project.pluginManager.withPlugin('java-base', new Action<AppliedPlugin>() {
            @Override
            void execute(AppliedPlugin appliedPlugin) {
                TaskProvider<DefaultTask> allJacocoReports = null
                if (project.childProjects.isEmpty()) {
                    allJacocoReports = project.tasks.register('allJacocoReports', DefaultTask,
                        new Action<DefaultTask>() {
                            @Override
                            void execute(DefaultTask t) {
                                t.enabled = false
                                t.group = 'Reporting'
                                t.description = 'Executes all JaCoCo reports.'
                            }
                        })
                }
                addProjectEvaluatedListener(project, new JacocoProjectEvaluatedListener(allJacocoReports))
            }
        })
    }

    private void configureRootProject(Project project) {
        project.tasks.register(AGGREGATE_JACOCO_REPORT_TASK_NAME, JacocoReport,
            new Action<JacocoReport>() {
                @Override
                void execute(JacocoReport t) {
                    t.enabled = false
                    t.group = 'Reporting'
                    t.description = 'Generate aggregate Jacoco coverage report.'

                    t.reports(new Action<JacocoReportsContainer>() {
                        @Override
                        void execute(JacocoReportsContainer reports) {
                            reports.html.required.set(true)
                            reports.xml.required.set(true)
                        }
                    })
                }
            })

        addAllProjectsEvaluatedListener(project, new JacocoAllProjectsEvaluatedListener())
        addTaskGraphReadyListener(project, new JacocoTaskGraphReadyListener())
    }

    @Named('jacoco')
    @DependsOn(['testing'])
    private class JacocoProjectEvaluatedListener implements ProjectEvaluatedListener {
        private final TaskProvider<DefaultTask> allJacocoReports

        JacocoProjectEvaluatedListener(TaskProvider<DefaultTask> allJacocoReports) {
            this.allJacocoReports = allJacocoReports
        }

        @Override
        void projectEvaluated(Project project) {
            ProjectConfigurationExtension config = resolveConfig(project)
            setEnabled(config.coverage.jacoco.enabled)

            JacocoPluginExtension jacocoExt = project.extensions.findByType(JacocoPluginExtension)
            jacocoExt.toolVersion = config.coverage.jacoco.toolVersion

            project.pluginManager.withPlugin('java-base') {
                // Do not aggregate root report if it does not have tests #198
                if (isRootProject(project) && !config.coverage.jacoco.hasTestSourceSets(project)) {
                    return
                }

                Set<JacocoReport> reportTasks = []
                project.tasks.withType(Test) { Test testTask ->
                    JacocoReport reportTask = configureJacocoReportTask(project, testTask)
                    reportTask.enabled &= testTask.enabled & config.coverage.jacoco.enabled
                    if (reportTask.enabled) {
                        config.coverage.jacoco.testTasks() << testTask
                        config.coverage.jacoco.reportTasks() << reportTask
                        config.coverage.jacoco.projects() << project
                        reportTasks << reportTask
                    }
                }
                if (allJacocoReports) {
                    allJacocoReports.configure(new Action<DefaultTask>() {
                        @Override
                        void execute(DefaultTask t) {
                            t.enabled = config.coverage.jacoco.enabled && reportTasks.size() > 0
                            t.dependsOn(reportTasks)
                        }
                    })
                }
            }
        }
    }

    @Named('jacoco')
    @DependsOn(['testing'])
    private class JacocoAllProjectsEvaluatedListener implements AllProjectsEvaluatedListener {
        @Override
        void allProjectsEvaluated(Project rootProject) {
            configureJacocoReports(rootProject)
        }
    }

    @Named('jacoco')
    @DependsOn(['base'])
    private class JacocoTaskGraphReadyListener implements TaskGraphReadyListener {
        @Override
        void taskGraphReady(Project rootProject, TaskExecutionGraph graph) {
            configureAggregates(rootProject, graph)
        }
    }

    static String resolveJacocoReportTaskName(String name) {
        return 'jacoco' + StringUtils.capitalize(name) + 'Report'
    }

    @CompileDynamic
    private void configureAggregates(Project project, TaskExecutionGraph graph) {
        ProjectConfigurationExtension config = resolveConfig(project)

        Set<Test> tt = new LinkedHashSet<>(config.testing.testTasks())
        Set<Test> itt = new LinkedHashSet<>(config.testing.integrationTasks())
        Set<Test> ftt = new LinkedHashSet<>(config.testing.functionalTestTasks())

        project.childProjects.values().each {
            Testing e = resolveConfig(it).testing
            if (e.enabled) {
                tt.addAll(e.testTasks())
                itt.addAll(e.integrationTasks())
                ftt.addAll(e.functionalTestTasks())
            }
        }

        if (graph.hasTask(':' + AGGREGATE_JACOCO_REPORT_TASK_NAME)) {
            tt*.ignoreFailures = true
            itt*.ignoreFailures = true
            ftt*.ignoreFailures = true
        }
    }

    @CompileDynamic
    private static JacocoReport configureJacocoReportTask(Project project, Test testTask) {
        ProjectConfigurationExtension config = resolveConfig(project)

        String taskName = resolveJacocoReportTaskName(testTask.name)

        Task jacocoReportTask = project.tasks.findByName(taskName)

        if (!jacocoReportTask) {
            jacocoReportTask = project.tasks.create(taskName, JacocoReport) { t ->
                t.dependsOn testTask
                t.group = 'Reporting'
                t.description = "Generates code coverage report for the ${testTask.name} task."

                t.jacocoClasspath = project.configurations.jacocoAnt
                t.executionData testTask

                t.reports {
                    html.outputLocation.set(project.file("${project.reporting.baseDirectory.get().asFile.path}/jacoco/${testTask.name}/html"))
                    xml.outputLocation.set(project.file("${project.reporting.baseDirectory.get().asFile.path}/jacoco/${testTask.name}/jacocoTestReport.xml"))
                }
            }
        }

        jacocoReportTask.configure { t ->
            Set<Project> projects = [project] as Set

            if (config.coverage.jacoco.includeProjectDependencies) {
                project.configurations.findByName(testTask.name + 'Implementation')?.allDependencies?.each { d ->
                    if (d instanceof ProjectDependency) projects << d.dependencyProject
                }
                project.configurations.findByName(testTask.name + 'RuntimeOnly')?.allDependencies?.each { d ->
                    if (d instanceof ProjectDependency) projects << d.dependencyProject
                }
            }

            t.additionalSourceDirs.from project.files(resolveSourceDirs(config, projects))
            t.additionalClassDirs.from project.files(resolveClassDirs(config, projects))
            t.sourceDirectories.from project.files(resolveSourceDirs(config, projects))
            t.classDirectories.from project.files(resolveClassDirs(config, projects))
            adjustClassDirectories(t, config.coverage.jacoco.excludes)

            t.enabled = config.coverage.jacoco.enabled
            t.reports {
                xml.required.set(true)
                csv.required.set(false)
                html.required.set(true)
            }
        }

        jacocoReportTask
    }

    private static FileCollection resolveSourceDirs(ProjectConfigurationExtension config, Project project) {
        project.files(PluginUtils.resolveMainSourceDirs(project))
            .from(config.coverage.jacoco.additionalSourceDirs.files.flatten().unique())
    }

    @CompileDynamic
    private static FileCollection resolveClassDirs(ProjectConfigurationExtension config, Project project) {
        def sourceSets = PluginUtils.resolveSourceSets(project)
        if (sourceSets) {
            return project.files(sourceSets.main.output.classesDirs*.path.flatten().unique())
                .from(config.coverage.jacoco.additionalClassDirs.files.flatten().unique())
        }
        project.files() // empty
    }

    private static FileCollection resolveSourceDirs(ProjectConfigurationExtension config, Collection<Project> projects) {
        config.project.files(projects.collect { resolveSourceDirs(config, it) }.flatten().unique())
    }

    private static FileCollection resolveClassDirs(ProjectConfigurationExtension config, Collection<Project> projects) {
        config.project.files(projects.collect { resolveClassDirs(config, it) }.flatten().unique())
    }

    private void configureJacocoReports(Project project) {
        ProjectConfigurationExtension config = resolveConfig(project)
        if (!config.coverage.jacoco.enabled) {
            return
        }

        JacocoPluginExtension jacocoExt = project.extensions.findByType(JacocoPluginExtension)
        jacocoExt.toolVersion = config.coverage.jacoco.toolVersion

        Set<Project> projects = new LinkedHashSet<>(config.coverage.jacoco.projects())
        Set<Test> testTasks = new LinkedHashSet<>(config.coverage.jacoco.testTasks())
        Set<JacocoReport> reportTasks = new LinkedHashSet<>(config.coverage.jacoco.reportTasks())
        Set<String> excludes = new LinkedHashSet<>()

        project.childProjects.values().each {
            Jacoco e = resolveConfig(it).coverage.jacoco
            if (e.enabled) {
                projects.addAll(e.projects())
                testTasks.addAll(e.testTasks())
                reportTasks.addAll(e.reportTasks())
                excludes.addAll(e.excludes)
            }
        }

        project.tasks.named(AGGREGATE_JACOCO_REPORT_TASK_NAME, JacocoReport, new Action<JacocoReport>() {
            @Override
            @CompileDynamic
            void execute(JacocoReport t) {
                t.enabled = config.coverage.jacoco.enabled

                t.dependsOn testTasks + reportTasks
                t.executionData(project.files(reportTasks.executionData.files.flatten()))

                t.sourceDirectories.from project.files(resolveSourceDirs(config, projects))
                t.classDirectories.from project.files(resolveClassDirs(config, projects))
                t.additionalSourceDirs.from project.files(resolveSourceDirs(config, projects))
                t.additionalClassDirs.from project.files(resolveClassDirs(config, projects))

                t.reports(new Action<JacocoReportsContainer>() {
                    @Override
                    void execute(JacocoReportsContainer reports) {
                        reports.html.outputLocation.set(config.coverage.jacoco.aggregateReportHtmlFile)
                        reports.xml.outputLocation.set(config.coverage.jacoco.aggregateReportXmlFile)
                    }
                })

                adjustClassDirectories(t, excludes)
            }
        })
    }

    @CompileDynamic
    private static void adjustClassDirectories(JacocoReport t, Set<String> excludes) {
        if (excludes) {
            t.classDirectories.setFrom(t.project.files(t.classDirectories.files.collect { d ->
                t.project.fileTree(dir: d, exclude: excludes)
            }))
            t.additionalClassDirs.setFrom(t.project.files(t.additionalClassDirs.files.collect { d ->
                t.project.fileTree(dir: d, exclude: excludes)
            }))
        }
    }
}
