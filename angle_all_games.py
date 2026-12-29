#!/usr/bin/env python3
import subprocess
import sys

def jalankan_perintah(perintah):
    try:
        proses = subprocess.run(perintah, shell=True, capture_output=True, text=True)
        return proses.returncode == 0
    except Exception:
        return False

def aktifkan_angle_semua_game():
    print("==================================================")
    print(" PENGAKTIF DRIVER GRAFIK ANGLE (SEMUA GAME ANDROID)")
    print("==================================================")

    # 1. Paksa SEMUA aplikasi dan game menggunakan driver grafik ANGLE
    perintah_all = "settings put global angle_gl_driver_all_angle 1"

    # 2. Tampilkan kotak dialog / notifikasi bawaan bahwa ANGLE aktif saat membuka game
    perintah_dialog = "settings put global show_angle_in_use_dialog_box 1"

    hasil1 = jalankan_perintah(perintah_all)
    hasil2 = jalankan_perintah(perintah_dialog)

    if hasil1:
        print("[BERHASIL] Seluruh game dan aplikasi sekarang aktif menggunakan driver grafik ANGLE!")
        print("          Semua render OpenGL ES otomatis diproses lewat Vulkan.")
    else:
        print("[GAGAL] Pastikan Anda menjalankan perintah ini lewat Termux (dengan Shizuku/ADB/Root).")

def matikan_angle_semua_game():
    print("Mengembalikan driver grafik ke standar bawaan...")
    jalankan_perintah("settings put global angle_gl_driver_all_angle 0")
    jalankan_perintah("settings delete global angle_gl_driver_all_angle")
    jalankan_perintah("settings put global show_angle_in_use_dialog_box 0")
    print("[BERHASIL] Pengaturan ANGLE untuk semua game telah dinonaktifkan.")

if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1].lower() == "off":
        matikan_angle_semua_game()
    else:
        aktifkan_angle_semua_game()
