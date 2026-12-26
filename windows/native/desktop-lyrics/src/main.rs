#![windows_subsystem = "windows"]

macro_rules! log {
    ($($arg:tt)*) => {
        if $crate::logging::enabled() {
            $crate::logging::write(&format!($($arg)*));
        }
    };
}

mod app;
mod art;
mod config;
mod focus;
mod gfx;
mod http;
mod icon_art;
mod local;
mod logging;
mod lyrics;
mod palette;
mod settings;
mod sim;
mod source;
mod startup;
mod text;
mod tray;

use windows::core::{w, HSTRING};
use windows::Win32::UI::HiDpi::{
    SetProcessDpiAwarenessContext, DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2,
};
use windows::Win32::UI::WindowsAndMessaging::{MessageBoxW, MB_ICONERROR};

pub fn log(msg: impl AsRef<str>) {
    if logging::enabled() {
        logging::write(msg.as_ref());
    }
}

fn main() {
    unsafe {
        let _ = SetProcessDpiAwarenessContext(DPI_AWARENESS_CONTEXT_PER_MONITOR_AWARE_V2);
    }
    logging::init(std::env::args().any(|arg| arg == "--log"));
    if let Err(error) = app::run(Some("melox".into())) {
        unsafe {
            MessageBoxW(
                None,
                &HSTRING::from(format!("Desktop lyrics could not start:\n{error}")),
                w!("Melox"),
                MB_ICONERROR,
            );
        }
    }
}
