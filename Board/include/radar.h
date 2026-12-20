#pragma once

#include <Arduino.h>

//I'll create a bunch of functions I need instead of using the functions provided by C++ because PIO is limiting the functions that I can use 

//HC-SR04 (Ultra Sound radar)
class Radar
{

private:

    //Modify the pins the radar is plugged into here
    const uint8_t m_trig = 12;
    const uint8_t m_echo = 13;


    //constants
    const uint32_t min_distance = 20;//Radar's min distance in mm
    const uint32_t max_distance = 4000;//Radar's max distance in mm

    const uint32_t FAULTY_HARDWARE_TIMEOUT = 1000000;//3ms Default time echo goes back to 0 in case nothing is around it (in micros)
    const uint32_t SPEED_OF_SOUND = 343;//speed of sound in m/s

    const uint32_t SCAN_FAILED_TIMEOUT = 250;//micros
    const uint32_t DEFAULT_SCAN_TIMEOUT = 2000;//micros

    const uint32_t PreTriggerLowSafetyDuration = 20;//in micros
    const uint32_t TiggerDuration = 10;//in micros




    //attributes
    uint32_t m_timeout;
    uint8_t m_precision;


    //Helpers
    
    //clamps my % between 0 and 100 (the variable is unsigned so it can't be a negative number)
    void Clamp100(uint8_t &value);
    void CoverageToTime(uint8_t &coverage);
    void TriggerScan();
    bool IsHardwareFaulty();
    bool HasScanFailed();
    uint32_t ProcessScan();
    uint32_t HandleScanRoutine();

public:

    void Init(uint8_t &coverage, uint8_t& precision);

    void SetCoverage(uint8_t& coverage);
    void SetPrecision(uint8_t& precision);
    uint32_t Scan();

    //constructor
    Radar();
};