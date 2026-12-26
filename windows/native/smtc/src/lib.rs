use windows::{
    core::{Error, GUID, HSTRING, Interface, PCWSTR},
    Foundation::{TimeSpan, TypedEventHandler},
    Media::{
        MediaPlaybackStatus, MediaPlaybackType,
        Playback::MediaPlayer,
        PlaybackPositionChangeRequestedEventArgs, SystemMediaTransportControls,
        SystemMediaTransportControlsButtonPressedEventArgs,
        SystemMediaTransportControlsTimelineProperties,
    },
    Storage::{
        FileProperties::ThumbnailMode,
        StorageFile,
        Streams::RandomAccessStreamReference,
    },
    Win32::{
        System::Com::{CoCreateInstance, CLSCTX_INPROC_SERVER},
        UI::{
            Shell::ITaskbarList3,
        },
    },
};

#[unsafe(no_mangle)]
pub extern "system" fn melox_taskbar_create() -> *mut core::ffi::c_void {
    unsafe {
        CoCreateInstance::<_, ITaskbarList3>(
            &GUID::from_u128(0x56fdf344_fd6d_11d0_958a_006097c9a090),
            None,
            CLSCTX_INPROC_SERVER,
        )
        .and_then(|taskbar| {
            taskbar.HrInit()?;
            Ok(taskbar.into_raw())
        })
        .unwrap_or(std::ptr::null_mut())
    }
}

pub struct SmtcHost {
    player: MediaPlayer,
    smtc: SystemMediaTransportControls,
}

impl SmtcHost {
    fn new() -> Result<Self, Error> {
        let player = MediaPlayer::new()?;
        player.CommandManager()?.SetIsEnabled(false)?;
        let smtc = player.SystemMediaTransportControls()?;
        smtc.SetIsEnabled(true)?;
        smtc.SetIsPlayEnabled(true)?;
        smtc.SetIsPauseEnabled(true)?;
        smtc.SetIsPreviousEnabled(true)?;
        smtc.SetIsNextEnabled(true)?;
        Ok(Self { player, smtc })
    }

    fn subscribe(&self, on_button: extern "system" fn(i32), on_position: extern "system" fn(i64)) -> Result<(), Error> {
        self.smtc.ButtonPressed(&TypedEventHandler::<
            SystemMediaTransportControls,
            SystemMediaTransportControlsButtonPressedEventArgs,
        >::new(move |_, event| {
            if let Some(event) = event {
                on_button(event.Button()?.0);
            }
            Ok(())
        }))?;
        self.smtc.PlaybackPositionChangeRequested(&TypedEventHandler::<
            SystemMediaTransportControls,
            PlaybackPositionChangeRequestedEventArgs,
        >::new(move |_, event| {
            if let Some(event) = event {
                on_position(event.RequestedPlaybackPosition()?.Duration / 10_000);
            }
            Ok(())
        }))?;
        Ok(())
    }

    fn update_display(&self, title: PCWSTR, artist: PCWSTR, album: PCWSTR, path: PCWSTR) -> Result<(), Error> {
        let updater = self.smtc.DisplayUpdater()?;
        updater.ClearAll()?;
        updater.SetType(MediaPlaybackType::Music)?;
        let properties = updater.MusicProperties()?;
        properties.SetTitle(&HSTRING::from(unsafe { title.to_string()? }))?;
        properties.SetArtist(&HSTRING::from(unsafe { artist.to_string()? }))?;
        properties.SetAlbumTitle(&HSTRING::from(unsafe { album.to_string()? }))?;
        let path = HSTRING::from(unsafe { path.to_string()? });
        if let Ok(file) = StorageFile::GetFileFromPathAsync(&path) {
            if let Ok(file) = file.get() {
                if let Ok(operation) = file.GetThumbnailAsyncOverloadDefaultSizeDefaultOptions(ThumbnailMode::MusicView) {
                    if let Ok(thumbnail) = operation.get() {
                        if let Ok(reference) = RandomAccessStreamReference::CreateFromStream(&thumbnail) {
                            updater.SetThumbnail(&reference)?;
                        }
                    }
                }
            }
        }
        updater.Update()
    }

    fn update_state(&self, status: i32) -> Result<(), Error> {
        self.smtc.SetPlaybackStatus(MediaPlaybackStatus(status))
    }

    fn update_timeline(&self, position_ms: i64, duration_ms: i64) -> Result<(), Error> {
        let properties = SystemMediaTransportControlsTimelineProperties::new()?;
        properties.SetStartTime(time_span(0))?;
        properties.SetEndTime(time_span(duration_ms))?;
        properties.SetMinSeekTime(time_span(0))?;
        properties.SetMaxSeekTime(time_span(duration_ms))?;
        properties.SetPosition(time_span(position_ms))?;
        self.smtc.UpdateTimelineProperties(&properties)
    }
}

impl Drop for SmtcHost {
    fn drop(&mut self) {
        let _ = self.player.Close();
    }
}

fn time_span(milliseconds: i64) -> TimeSpan {
    TimeSpan { Duration: milliseconds.saturating_mul(10_000) }
}

fn result_code(result: Result<(), Error>) -> i32 {
    match result {
        Ok(()) => 0,
        Err(error) => error.code().0,
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn melox_smtc_new() -> *mut SmtcHost {
    match SmtcHost::new() {
        Ok(host) => Box::into_raw(Box::new(host)),
        Err(_) => std::ptr::null_mut(),
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn melox_smtc_subscribe(
    host: &SmtcHost,
    on_button: extern "system" fn(i32),
    on_position: extern "system" fn(i64),
) -> i32 {
    result_code(host.subscribe(on_button, on_position))
}

#[unsafe(no_mangle)]
pub extern "system" fn melox_smtc_update_display(
    host: &SmtcHost,
    title: PCWSTR,
    artist: PCWSTR,
    album: PCWSTR,
    path: PCWSTR,
) -> i32 {
    result_code(host.update_display(title, artist, album, path))
}

#[unsafe(no_mangle)]
pub extern "system" fn melox_smtc_update_state(host: &SmtcHost, status: i32) -> i32 {
    result_code(host.update_state(status))
}

#[unsafe(no_mangle)]
pub extern "system" fn melox_smtc_update_timeline(host: &SmtcHost, position_ms: i64, duration_ms: i64) -> i32 {
    result_code(host.update_timeline(position_ms, duration_ms))
}

#[unsafe(no_mangle)]
pub extern "system" fn melox_smtc_close(host: *mut SmtcHost) {
    if !host.is_null() {
        drop(unsafe { Box::from_raw(host) });
    }
}
