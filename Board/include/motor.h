#pragma once

#include <stdint.h>
#include <Arduino.h>
#include <Stepper.h>
#include "Index_handler.h"

//ULN2003AN (Stepper Motor Controller)
class Motor
{

private:

  //Modify the pins the step motor controller is plugged into here
    const int m_in1 = 8;
    const int m_in2 = 4;
    const int m_in3 = 7;
    const int m_in4 = 2;

    const int m_steps_per_rev = 2048;
    const int m_rpm = 15;

    const size_t SIZE = 12;
    const uint16_t PERMITTED_NO_OF_SCANS[12] = {1,2,4,8,16,32,64,128,256,512,1024,2048};

    //attributes
    uint16_t m_scan_rate;
    Index m_index;
    int16_t m_sweep_angle;
    Stepper motor;

    void ResetPosition();
    void InitScanMode();
    void ReleaseMotor();

    uint16_t BinarySearch(uint16_t requested_scan_rate, size_t size, const uint16_t* arr);

public:

    void Init(uint16_t scan_rate);
    void SetScanRate(uint16_t scan_rate);
    void Rotate();

    //Constructor;
    Motor();
};