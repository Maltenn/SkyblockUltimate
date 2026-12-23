//! Reads a game log and crash report after the game stopped and says, in one short line, what went
//! wrong and which mod is to blame (docs/launcher.md §11: better than "the game crashed").

use serde::Serialize;

#[derive(Debug, Clone, PartialEq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Diagnosis {
    /// One short sentence for the UI.
    pub summary: String,
    /// Mod ids or names to blame, most likely first.
    pub suspects: Vec<String>,
    /// Path of the crash report the game wrote, if any.
    pub report: Option<String>,
}

/// `exit_code` 0 without a crash report means a normal quit: `None`, whatever the log grumbles about (a mixin
/// that may fail does, and the game runs on). Only running out of memory is worth a word then too.
pub fn diagnose(log: &str, crash_report: Option<&str>, exit_code: Option<i32>) -> Option<Diagnosis> {
    let report = after(log, "Crash report saved to:").map(|s| s.trim_start_matches("#@!@#").trim().to_string());
    let mut suspects = Vec::new();

    if log.contains("java.lang.OutOfMemoryError") {
        return Some(Diagnosis { summary: "Out of memory. Give the game more memory.".into(), suspects, report });
    }
    if exit_code == Some(0) && report.is_none() && crash_report.is_none() {
        return None;
    }
    // Java itself did not come up. The wording is HotSpot's.
    if log.contains("Could not reserve enough space")
        || log.contains("There is insufficient memory for the Java Runtime Environment")
    {
        let summary = "Not enough free memory on this PC. Close other programs or lower Memory in Settings.".into();
        return Some(Diagnosis { summary, suspects, report });
    }
    if log.contains("Could not create the Java Virtual Machine") {
        let summary = "Java didn't start. Check the Java arguments in Settings.".into();
        return Some(Diagnosis { summary, suspects, report });
    }
    if log.contains("Incompatible mods found!") || log.contains("Mod resolution encountered an incompatible mod set") {
        for line in log.lines() {
            let t = line.trim_start_matches(['\t', ' ', '-']);
            if let Some(rest) = t.strip_prefix("Mod '") {
                if let Some((name, _)) = rest.split_once('\'') {
                    push(&mut suspects, name);
                }
            } else if let Some(rest) = t.strip_prefix("Remove mod '")
                && let Some((name, _)) = rest.split_once('\'')
            {
                push(&mut suspects, name);
            }
        }
        return Some(Diagnosis { summary: "Mods don't fit together.".into(), suspects, report });
    }
    for line in log.lines() {
        if let Some(rest) = after(line, "Mixin apply for mod ")
            && let Some(id) = rest.split_whitespace().next()
        {
            push(&mut suspects, id);
        }
    }
    if let Some(text) = crash_report {
        let mut in_suspects = false;
        for line in text.lines() {
            let t = line.trim();
            if t.starts_with("Suspected Mod") {
                in_suspects = true;
                if let Some((_, rest)) = t.split_once(':')
                    && !rest.trim().is_empty()
                    && rest.trim() != "None"
                {
                    push(&mut suspects, rest.trim().split(',').next().unwrap_or("").trim());
                }
                continue;
            }
            if in_suspects {
                if t.is_empty() || t.starts_with("Stacktrace") || t.starts_with("--") {
                    in_suspects = false;
                } else if !t.starts_with("Issue tracker") && !t.starts_with("at ") && t != "None" {
                    push(&mut suspects, t.split(',').next().unwrap_or(t).trim());
                }
            }
        }
    }
    let crashed = report.is_some() || crash_report.is_some() || exit_code.is_some_and(|c| c != 0);
    if !crashed && suspects.is_empty() {
        return None;
    }
    let summary = match suspects.first() {
        Some(s) => format!("Crashed. Likely cause: {s}."),
        None => match exit_code {
            Some(c) if c != 0 => format!("Crashed (exit code {c})."),
            _ => "Crashed.".into(),
        },
    };
    Some(Diagnosis { summary, suspects, report })
}

fn after<'a>(text: &'a str, marker: &str) -> Option<&'a str> {
    text.find(marker).map(|i| text[i + marker.len()..].lines().next().unwrap_or("").trim())
}

fn push(list: &mut Vec<String>, item: &str) {
    let item = item.trim();
    if !item.is_empty() && !list.iter().any(|x| x == item) {
        list.push(item.to_string());
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn normal_quit_is_quiet() {
        assert_eq!(diagnose("[Render thread/INFO]: Stopping!\n", None, Some(0)), None);
    }

    #[test]
    fn out_of_memory() {
        let d = diagnose(
            "Exception in thread \"Render thread\" java.lang.OutOfMemoryError: Java heap space",
            None,
            Some(1),
        )
        .unwrap();
        assert!(d.summary.starts_with("Out of memory"));
    }

    #[test]
    fn incompatible_mods_name_the_mods() {
        let log = "[main/ERROR]: Incompatible mods found!\n\
                   net.fabricmc.loader.impl.FormattedException: Some of your mods are incompatible with the game or each other!\n\
                   \t - Mod 'Sodium' (sodium) 0.7.0 is incompatible with any version of mod 'Iris' (iris)\n\
                   \t - Remove mod 'Iris' (iris).\n";
        let d = diagnose(log, None, Some(1)).unwrap();
        assert_eq!(d.summary, "Mods don't fit together.");
        assert_eq!(d.suspects, ["Sodium", "Iris"]);
    }

    #[test]
    fn mixin_failure_and_crash_report_suspects() {
        let log = "[Render thread/ERROR]: Mixin apply for mod moreculling failed moreculling.mixins.json:BlockMixin\n\
                   #@!@# Game crashed! Crash report saved to: #@!@# C:\\sbu\\crash-reports\\crash-2026-12-14.txt\n";
        let report = "---- Minecraft Crash Report ----\nDescription: Initializing game\n\nA detailed walkthrough...\n\
                      Suspected Mods: \n\tMore Culling (moreculling), Version: 1.2.0\n\t\tIssue tracker URL: https://x\n\
                      \tSkyblock Ultimate (skyblockultimate), Version: 0.2.0\nStacktrace:\n";
        let d = diagnose(log, Some(report), Some(-1)).unwrap();
        assert_eq!(d.summary, "Crashed. Likely cause: moreculling.");
        assert_eq!(d.suspects, ["moreculling", "More Culling (moreculling)", "Skyblock Ultimate (skyblockultimate)"]);
        assert_eq!(d.report.as_deref(), Some("C:\\sbu\\crash-reports\\crash-2026-12-14.txt"));
    }

    #[test]
    fn unknown_crash_still_says_so() {
        assert_eq!(diagnose("bye", None, Some(3)).unwrap().summary, "Crashed (exit code 3).");
    }

    #[test]
    fn a_normal_quit_after_a_harmless_mixin_failure_is_no_crash() {
        let log = "[main/WARN]: Mixin apply for mod moreculling failed moreculling.mixins.json:X\nStopping!\n";
        assert_eq!(diagnose(log, None, Some(0)), None);
        assert!(diagnose(log, None, Some(1)).unwrap().summary.contains("moreculling"));
    }

    #[test]
    fn java_that_does_not_start_is_explained() {
        let args = "Unrecognized VM option 'UseFoo'\nError: Could not create the Java Virtual Machine.\n";
        assert!(diagnose(args, None, Some(1)).unwrap().summary.contains("Java arguments"));
        let memory = "Error occurred during initialization of VM\nCould not reserve enough space for 16777216KB object heap\n\
                      Error: Could not create the Java Virtual Machine.\n";
        assert!(diagnose(memory, None, Some(1)).unwrap().summary.contains("lower Memory"));
    }
}
