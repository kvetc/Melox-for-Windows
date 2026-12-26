//! DirectWrite with MiSans supplied by the main application and loaded from
//! memory, including the variable weight axis and CJK glyphs.

use windows::core::{w, Interface, Result};
use windows::Win32::Graphics::DirectWrite::*;

pub struct Text {
    pub factory: IDWriteFactory,
    variable: Option<(IDWriteFactory6, IDWriteFontCollection2)>,
    _font_data: Option<Vec<u8>>,
}

fn tag(s: &[u8; 4]) -> DWRITE_FONT_AXIS_TAG {
    DWRITE_FONT_AXIS_TAG(u32::from_le_bytes(*s))
}

impl Text {
    pub fn new() -> Result<Self> {
        let factory: IDWriteFactory = unsafe { DWriteCreateFactory(DWRITE_FACTORY_TYPE_SHARED)? };
        let font_data =
            std::env::var_os("MELOX_FONT_PATH").and_then(|path| std::fs::read(path).ok());
        let variable = font_data
            .as_deref()
            .and_then(|data| unsafe { Self::load_mi_sans(&factory, data).ok() });
        log!("text: MiSans VF loaded: {}", variable.is_some());
        Ok(Text {
            factory,
            variable,
            _font_data: font_data,
        })
    }

    unsafe fn load_mi_sans(
        factory: &IDWriteFactory,
        data: &[u8],
    ) -> Result<(IDWriteFactory6, IDWriteFontCollection2)> {
        let f5: IDWriteFactory5 = factory.cast()?;
        let f6: IDWriteFactory6 = factory.cast()?;
        let loader = f5.CreateInMemoryFontFileLoader()?;
        f5.RegisterFontFileLoader(&loader)?;
        let file = loader.CreateInMemoryFontFileReference(
            &f5,
            data.as_ptr() as _,
            data.len() as u32,
            None,
        )?;
        let builder = f5.CreateFontSetBuilder()?;
        builder.AddFontFile(&file)?;
        let set = builder.CreateFontSet()?;
        let collection =
            f6.CreateFontCollectionFromFontSet(&set, DWRITE_FONT_FAMILY_MODEL_TYPOGRAPHIC)?;
        let (mut index, mut exists) = (0u32, Default::default());
        collection.FindFamilyName(w!("MiSans VF"), &mut index, &mut exists)?;
        if !exists.as_bool() {
            return Err(windows::core::Error::empty());
        }
        Ok((f6, collection))
    }

    /// A text format at `size` DIPs and an exact `weight` (100-900, fractional ok).
    pub fn format(&self, size: f32, weight: f32) -> Result<IDWriteTextFormat> {
        unsafe {
            if let Some((f6, collection)) = &self.variable {
                let axes = [
                    DWRITE_FONT_AXIS_VALUE {
                        axisTag: tag(b"wght"),
                        value: weight,
                    },
                    DWRITE_FONT_AXIS_VALUE {
                        axisTag: tag(b"wdth"),
                        value: 100.0,
                    },
                ];
                if let Ok(f) =
                    f6.CreateTextFormat(w!("MiSans VF"), collection, &axes, size, w!("en-us"))
                {
                    return f.cast();
                }
            }
            self.factory.CreateTextFormat(
                w!("Segoe UI"),
                None,
                DWRITE_FONT_WEIGHT(weight.round() as i32),
                DWRITE_FONT_STYLE_NORMAL,
                DWRITE_FONT_STRETCH_NORMAL,
                size,
                w!("en-us"),
            )
        }
    }

    /// Lay out `text`. `wrap` false = single line trimmed with an ellipsis.
    pub fn layout(
        &self,
        text: &str,
        format: &IDWriteTextFormat,
        max_w: f32,
        max_h: f32,
        wrap: bool,
    ) -> Result<IDWriteTextLayout> {
        unsafe {
            format.SetWordWrapping(if wrap {
                DWRITE_WORD_WRAPPING_WRAP
            } else {
                DWRITE_WORD_WRAPPING_NO_WRAP
            })?;
            let sign = self.factory.CreateEllipsisTrimmingSign(format)?;
            let trimming = DWRITE_TRIMMING {
                granularity: DWRITE_TRIMMING_GRANULARITY_CHARACTER,
                delimiter: 0,
                delimiterCount: 0,
            };
            format.SetTrimming(&trimming, &sign)?;
            let wide: Vec<u16> = text.encode_utf16().collect();
            self.factory
                .CreateTextLayout(&wide, format, max_w.max(1.0), max_h.max(1.0))
        }
    }

    pub fn marquee_layout(
        &self,
        text: &str,
        format: &IDWriteTextFormat,
        max_h: f32,
    ) -> Result<IDWriteTextLayout> {
        unsafe {
            format.SetWordWrapping(DWRITE_WORD_WRAPPING_NO_WRAP)?;
            let wide: Vec<u16> = text.encode_utf16().collect();
            self.factory
                .CreateTextLayout(&wide, format, 100_000.0, max_h.max(1.0))
        }
    }

    /// Letter spacing in DIPs (CSS letter-spacing) over the whole layout.
    pub fn letter_spacing(layout: &IDWriteTextLayout, len: usize, spacing: f32) {
        if let Ok(l1) = layout.cast::<IDWriteTextLayout1>() {
            unsafe {
                let _ = l1.SetCharacterSpacing(
                    0.0,
                    spacing,
                    0.0,
                    DWRITE_TEXT_RANGE {
                        startPosition: 0,
                        length: len as u32,
                    },
                );
            }
        }
    }

    /// Tabular figures, so the clock does not jitter as digits change.
    pub fn tabular(&self, layout: &IDWriteTextLayout, len: usize) {
        unsafe {
            if let Ok(t) = self.factory.CreateTypography() {
                let _ = t.AddFontFeature(DWRITE_FONT_FEATURE {
                    nameTag: DWRITE_FONT_FEATURE_TAG_TABULAR_FIGURES,
                    parameter: 1,
                });
                let _ = layout.SetTypography(
                    &t,
                    DWRITE_TEXT_RANGE {
                        startPosition: 0,
                        length: len as u32,
                    },
                );
            }
        }
    }
}
