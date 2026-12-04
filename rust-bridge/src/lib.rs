//! JNI entrypoints exposing WhatsFork's ZapFast-style Rust WhatsApp backend to Kotlin.

pub mod events;
pub mod worker;

use std::sync::{Arc, OnceLock};

use jni::JNIEnv;
use jni::objects::{JByteArray, JClass, JObject, JString, JValue};
use jni::sys::jbyteArray;

use crate::worker::BridgeRuntime;

static RUNTIME: OnceLock<BridgeRuntime> = OnceLock::new();

fn runtime() -> &'static BridgeRuntime {
    RUNTIME.get_or_init(|| {
        #[cfg(target_os = "android")]
        android_logger::init_once(
            android_logger::Config::default()
                .with_max_level(log::LevelFilter::Info)
                .with_tag("WhatsForkRust"),
        );
        BridgeRuntime::new().expect("failed to initialize WhatsFork Rust runtime")
    })
}

fn throw_runtime_exception(env: &mut JNIEnv, msg: &str) {
    let _ = env.throw_new("java/lang/RuntimeException", msg);
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_whatsfork_bridge_RustBridge_nativeConnect(
    mut env: JNIEnv,
    _class: JClass,
    db_path: JString,
    callback: JObject,
) {
    let path: String = match env.get_string(&db_path) {
        Ok(s) => s.into(),
        Err(e) => {
            throw_runtime_exception(&mut env, &format!("invalid dbPath: {e}"));
            return;
        }
    };

    let jvm = match env.get_java_vm() {
        Ok(vm) => vm,
        Err(e) => {
            throw_runtime_exception(&mut env, &format!("get_java_vm failed: {e}"));
            return;
        }
    };

    let global_cb = match env.new_global_ref(callback) {
        Ok(r) => Arc::new(r),
        Err(e) => {
            throw_runtime_exception(&mut env, &format!("new_global_ref failed: {e}"));
            return;
        }
    };

    let sink: worker::EventSink = Arc::new(move |bytes: Vec<u8>| {
        if let Ok(mut cb_env) = jvm.attach_current_thread() {
            if let Ok(jbytes) = cb_env.byte_array_from_slice(&bytes) {
                let obj = JObject::from(jbytes);
                let _ = cb_env.call_method(
                    global_cb.as_obj(),
                    "onEvent",
                    "([B)V",
                    &[JValue::Object(&obj)],
                );
            }
        }
    });

    if let Err(err) = runtime().connect(path, sink) {
        throw_runtime_exception(&mut env, &err.to_string());
    }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_whatsfork_bridge_RustBridge_nativeDisconnect(
    _env: JNIEnv,
    _class: JClass,
) {
    runtime().disconnect();
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_whatsfork_bridge_RustBridge_nativeSendCommand(
    mut env: JNIEnv,
    _class: JClass,
    command_bytes: JByteArray,
) -> jbyteArray {
    let bytes = match env.convert_byte_array(command_bytes) {
        Ok(b) => b,
        Err(e) => {
            throw_runtime_exception(&mut env, &format!("invalid command bytes: {e}"));
            return std::ptr::null_mut();
        }
    };

    match runtime().send_command(&bytes) {
        Ok(resp) => match env.byte_array_from_slice(&resp) {
            Ok(arr) => arr.into_raw(),
            Err(e) => {
                throw_runtime_exception(&mut env, &format!("byte_array_from_slice failed: {e}"));
                std::ptr::null_mut()
            }
        },
        Err(err) => {
            throw_runtime_exception(&mut env, &err.to_string());
            std::ptr::null_mut()
        }
    }
}
