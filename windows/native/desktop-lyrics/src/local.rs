use std::io::{BufRead, Write};
use std::sync::mpsc::Sender;
use std::time::Instant;

use base64::{engine::general_purpose::STANDARD as BASE64, Engine as _};
use serde::Deserialize;

use crate::lyrics::{Line, LyricsResult, Word};
use crate::source::{Event, Playback, Wake};

#[derive(Clone, Debug, Deserialize, PartialEq)]
#[serde(default)]
pub struct DesktopSettings {
    pub enabled: bool,
    pub alignment: String,
    pub secondary_content: String,
    pub main_font_size: f32,
    pub secondary_font_size: f32,
    pub text_weight: f32,
    pub hide_on_fullscreen: bool,
    pub hide_on_pause: bool,
    pub hide_when_no_lyrics: bool,
    pub lock_position: bool,
    pub card_style: String,
    pub background_opacity: f32,
    pub top_info: bool,
    pub x: i32,
    pub y: i32,
    pub w: i32,
    pub h: i32,
}

impl Default for DesktopSettings {
    fn default() -> Self {
        DesktopSettings {
            enabled: false,
            alignment: "center".into(),
            secondary_content: "auto".into(),
            main_font_size: 28.0,
            secondary_font_size: 20.0,
            text_weight: 500.0,
            hide_on_fullscreen: true,
            hide_on_pause: true,
            hide_when_no_lyrics: false,
            lock_position: false,
            card_style: "transparent".into(),
            background_opacity: 1.0,
            top_info: false,

            x: -1,
            y: -1,
            w: 600,
            h: 92,
        }
    }
}

#[derive(Debug, Deserialize)]
struct State {
    #[serde(rename = "type")]
    kind: String,
    track: Option<Track>,
    settings: Option<DesktopSettings>,
    visible: Option<bool>,
}

#[derive(Debug, Deserialize)]
struct Track {
    #[serde(default)]
    id: String,
    title: String,
    artist: String,
    album: String,
    duration_ms: i64,
    position_ms: i64,
    #[serde(default = "default_playback_rate")]
    playback_rate: f32,
    playing: bool,
    thumbnail: Option<String>,
    lines: Vec<LocalLine>,
}

impl Track {
    fn key(&self) -> String {
        if self.id.is_empty() {
            format!("{}\u{241f}{}", self.artist, self.title)
        } else {
            format!(
                "{}\u{241f}{}\u{241f}{}",
                self.artist, self.title, self.album
            )
        }
    }
}

#[derive(Debug, Deserialize)]
struct LocalLine {
    start_ms: i64,
    end_ms: i64,
    text: String,
    #[serde(default)]
    words: Vec<LocalWord>,
    translation: Option<String>,
}

#[derive(Debug, Deserialize)]
struct LocalWord {
    start_ms: i64,
    end_ms: i64,
    text: String,
}

fn default_playback_rate() -> f32 {
    1.0
}

pub fn spawn(tx: Sender<Event>, waker: impl Wake) {
    std::thread::Builder::new()
        .name("melox-local-ipc".into())
        .spawn(move || {
            let stdin = std::io::stdin();
            for line in stdin.lock().lines() {
                let Ok(line) = line else { break };
                let state = match serde_json::from_str::<State>(&line) {
                    Ok(state) => state,
                    Err(error) => {
                        log!("local: invalid message: {error}");
                        continue;
                    }
                };
                match state.kind.as_str() {
                    "shutdown" => {
                        let _ = tx.send(Event::Shutdown);
                        waker.wake();
                        return;
                    }
                    "state" => {
                        if let Some(settings) = state.settings {
                            let _ = tx.send(Event::Settings(settings));
                            waker.wake();
                        }
                        if let Some(visible) = state.visible {
                            let _ = tx.send(Event::Visibility(visible));
                            waker.wake();
                        }
                        let Some(track) = state.track else {
                            let _ = tx.send(Event::Playback(None));
                            waker.wake();
                            continue;
                        };

                        let key = track.key();
                        let thumbnail = track
                            .thumbnail
                            .as_deref()
                            .and_then(|data| BASE64.decode(data).ok());
                        let playback = Playback {
                            title: track.title,
                            artist: track.artist,
                            album: track.album,
                            duration_ms: track.duration_ms,
                            playing: track.playing,
                            position_ms: track.position_ms,
                            playback_rate: track.playback_rate,
                            captured: Instant::now(),
                            thumbnail,
                        };
                        let result = LyricsResult {
                            lines: track
                                .lines
                                .iter()
                                .map(|line| Line {
                                    start_ms: line.start_ms,
                                    end_ms: line.end_ms,
                                    text: line.text.clone(),
                                    words: line
                                        .words
                                        .iter()
                                        .map(|word| Word {
                                            start_ms: word.start_ms,
                                            end_ms: word.end_ms,
                                            text: word.text.clone(),
                                        })
                                        .collect(),
                                    instrumental: false,
                                })
                                .collect(),
                            translations: track
                                .lines
                                .iter()
                                .map(|line| line.translation.clone())
                                .collect(),
                            synced: true,
                            source: "local".into(),
                            track: String::new(),
                            artist: String::new(),
                        };
                        let _ = tx.send(Event::Playback(Some(playback)));
                        let _ = tx.send(Event::Lyrics { key, result });
                        waker.wake();
                    }
                    _ => {}
                }
            }
            let _ = tx.send(Event::Shutdown);
            waker.wake();
        })
        .expect("spawn local IPC thread");
}

pub fn emit_disabled() {
    let mut stdout = std::io::stdout().lock();
    let _ = writeln!(stdout, "{{\"type\":\"disabled\"}}");
    let _ = stdout.flush();
}

pub fn emit_geometry(x: i32, y: i32, w: i32, h: i32) {
    let message = serde_json::json!({"type":"geometry","x":x,"y":y,"w":w,"h":h});
    let mut stdout = std::io::stdout().lock();
    let _ = writeln!(stdout, "{message}");
    let _ = stdout.flush();
}
