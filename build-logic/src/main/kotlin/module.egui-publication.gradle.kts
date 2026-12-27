// EGUI SDK 发布约定：单模块单 artifact（com.elegantgeek.egui:egui:0.11.1）。
// 不复用 Miuix 的 group / url / 签名元数据；不要求 signing 或云端凭据。
// 本地仓库：rootProject/build/repository/local（仓库名 "local"）；
// publishToMavenLocal 与 publishAllPublicationsToLocalRepository 任务均由 maven-publish 生成。

plugins {
    `maven-publish`
}

group = BuildConfig.EGUI_SDK_GROUP
version = BuildConfig.EGUI_SDK_VERSION

val projectUrl = "https://github.com/ElegantGeek/egui"

publishing {
    repositories {
        maven {
            name = "local"
            url = uri(rootProject.layout.buildDirectory.dir("repository/local"))
        }
    }

    publications.withType<MavenPublication> {
        pom {
            name.set("egui")
            description.set("EGUI SDK — Miuix add-on component layer (PopupDeck, fixed theme colors, glass floating navigation bar, pure UI panels)")
            url.set(projectUrl)
            licenses {
                license {
                    name.set("The Apache Software License, Version 2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0")
                }
            }
            issueManagement {
                system.set("GitHub")
                url.set("$projectUrl/issues")
            }
            scm {
                connection.set("scm:git:https://github.com/ElegantGeek/egui.git")
                url.set(projectUrl)
            }
            developers {
                developer {
                    id.set("ElegantGeek")
                    name.set("ElegantGeek")
                    url.set("https://github.com/ElegantGeek")
                }
            }
        }
    }
}
