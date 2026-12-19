#pragma once

#include <stddef.h>
#include <stdint.h>


enum class ScanMode : uint8_t
{
    accurate,//8 steps sweep
    fast//4 steps sweep
};

constexpr uint8_t  no_of_fast_mode_scans = 6;
constexpr uint8_t  no_of_accurate_mode_scans = 14;


//In degrees
constexpr int16_t fast_mode_sweep_angle = 90;
constexpr int16_t accurate_mode_sweep_angle = 45;