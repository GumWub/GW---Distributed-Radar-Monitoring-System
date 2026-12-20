#pragma once

#include <Arduino.h>

#include "esp.h"
#include "motor.h"
#include "radar.h"

/**Our Board*/
class Board
{
private:
    //attributes
    ESP m_esp;
    Radar m_radar;
    Motor m_motor;

    uint8_t m_coverage = 100;
    uint8_t m_scans_per_sweep = 10;


    //These 2 methods handle the physical communication between the arduino and the esp
    void Send();
    void Receive();

    void SendScanReport();
    void SendData();
    void ReceiveData();
    
public:
    
    void Init();
    void HandleRoutine();
    

    //Constructor
    Board();
};