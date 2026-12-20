#include "radar.h"

    //I can't use some C++ functions for some reason

    //constructor
    Radar::Radar():
    m_timeout(DEFAULT_SCAN_TIMEOUT),//3ms timeout default
    m_precision(4)
    {
    }










    void Radar::CoverageToTime(uint8_t &coverage)
    {
        Clamp100(coverage);
        uint32_t distance = ((static_cast<uint32_t>(coverage)*(max_distance - min_distance))/100) + min_distance;//in mm
        m_timeout = distance*2000 /SPEED_OF_SOUND ;/*to micros*/
    }










    //Evil Branchless Clamp hack
    void Radar::Clamp100(uint8_t &value)
    {
        uint8_t cmp = (value<100);
        value = value*(cmp) + 100*(1-(cmp));
    }










    void Radar::Init(uint8_t &coverage, uint8_t& precision)
    {
        pinMode(m_trig, OUTPUT);
        pinMode(m_echo, INPUT);

        digitalWrite(m_trig, LOW);
        SetCoverage(coverage);
    }










    void Radar::TriggerScan()
    {
        digitalWrite(m_trig, LOW);
        delayMicroseconds(PreTriggerLowSafetyDuration);


        digitalWrite(m_trig, HIGH);
        delayMicroseconds(TiggerDuration);

        digitalWrite(m_trig, LOW);
    }










    bool Radar::IsHardwareFaulty()
    {
        //if echo stays high for a long time after a previous scan, we will assert that the hardware is faulty
        unsigned long start = micros();
        
        //blocking behaviour intended -- waits until the built in timout pulls echo to low, if it goes beyond this limit, the hardware is actually faulty
        while ((digitalRead(m_echo) == HIGH) && ((micros()-start) <= FAULTY_HARDWARE_TIMEOUT) );

        return (digitalRead(m_echo) == HIGH);
    }










    bool Radar::HasScanFailed()
    {
        //if echo never goes high ==> asser that the hardware is faulty/scan failure

        unsigned long start = micros();

        //blocking behaviour intended
        while ((digitalRead(m_echo) == LOW) && ((micros() - start) <= FAULTY_HARDWARE_TIMEOUT) );

        return (digitalRead(m_echo) == LOW);
    }











    uint32_t Radar::ProcessScan()
    {
        unsigned long start = micros();

        //blocking behaviour intended
        while(digitalRead(m_echo) == HIGH && ((micros() - start) <= (m_timeout + 10)) );

        unsigned long end = micros();

        if(digitalRead(m_echo) == HIGH)
            return 0;//0 -> 20 can be used for errors because the min distance measurable is 20

        uint32_t scan_result = static_cast<uint32_t>(static_cast<uint64_t>(end - start) * SPEED_OF_SOUND / 2000);
        return scan_result;
    }

    
    
    
    
    
    
    
    
    
    uint32_t Radar::HandleScanRoutine(){
        if(IsHardwareFaulty())
            return 1;//Faulty Hardware

        TriggerScan();

        if(HasScanFailed())
            return 1;//Faulty Hardware

        
        return ProcessScan();
    }










    uint32_t Radar::Scan(){

        uint8_t zeroes = 0;
        uint8_t measurements = 0;
        uint8_t error_codes = 0;
        uint32_t average = 0;

        Serial.println("--- Testing results ---");

        for(int i=0; i<m_precision; i++){

            uint32_t scan_res = HandleScanRoutine();

            Serial.print("Testing result:");
            Serial.println(scan_res);

            switch (scan_res)
            {
            case 0:
                zeroes ++;
                break;

            case 1:
                error_codes ++;
                break;

            case 2:
                error_codes ++;
                break;
            
            default:
                measurements ++;
                average += scan_res;
                break;
            }
        }
        Serial.println("--- End Tests ---");

        //Decision tree ==> if all of them are equal, error codes will lead
        if(error_codes >= zeroes && error_codes >= measurements)
            return 1;

        //zeroes has less importance than error codes but more important than measurements
        if(zeroes > error_codes && zeroes >= measurements)
            return 0;

        //only take measurements if it's the most dominant
        return average/measurements;
    }










    void Radar::SetCoverage(uint8_t &coverage){
        CoverageToTime(coverage);
    }