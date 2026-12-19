#pragma once

#include <stdint.h>

constexpr uint32_t min_distance = 20;//Radar's min distance in mm
constexpr uint32_t max_distance = 4000;//Radar's max distance in mm

constexpr uint32_t FAULTY_HARDWARE_TIMEOUT = 3000;//3ms Default time echo goes back to 0 in case nothing is around it (in micros)
constexpr uint32_t SPEED_OF_SOUND = 343;//speed of sound in m/s

constexpr uint32_t defaultSafetyTimeOut = 3000;//micros
constexpr uint32_t defaultTime = 2000;//micros

constexpr uint32_t PreTriggerLowSafetyDuration = 20;//in micros
constexpr uint32_t TiggerDuration = 10;//in micros