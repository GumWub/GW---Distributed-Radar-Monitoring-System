#pragma once

#include <stdint.h>
#include <Arduino.h>
#include <Stepper.h>

#include "motor_steps.h"

//ULN2003AN (Stepper Motor Controller)
class Motor
{

    struct Index{
        uint8_t step_index;
        bool isAscending;
    };

private:
  //Modify the pins the step motor controller is plugged into here
    const int m_in1 = 8;
    const int m_in2 = 4;
    const int m_in3 = 7;
    const int m_in4 = 2;

    const int steps_per_rev = 2048;
    const int rpm = 10;

    //attributes
    ScanMode m_mode;
    Index m_index;

    uint8_t m_no_of_scans;
    int16_t m_sweep_angle;

    Stepper motor;

    void SetNextIndex();
    int16_t GetNoOfSteps();

    void ResetPosition();
    void InitScanMode();
    void ReleaseMotor();

public:

    void Init(ScanMode mode);
    void SetScanMode(ScanMode mode);
    void Rotate();

    //Constructor;
    Motor();
};