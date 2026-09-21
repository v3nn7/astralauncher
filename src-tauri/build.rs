fn main() {
    println!("cargo:rerun-if-changed=resources/astra-client-multiversion.jar");
    tauri_build::build()
}
