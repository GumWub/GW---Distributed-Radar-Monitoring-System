    
    #include "board.h"

    
    
    
    
    
    
    
    
    
    //Constructor
    Board::Board():
    m_esp(),
    m_radar(),
    m_motor()
    {}
    
    
    
    
    
    
    
    
    
    
    void Board::Init()
    {
        m_esp.Init();
        m_radar.Init(m_coverage, m_precision);
        m_motor.Init(m_scans_per_sweep);
    }


    void Board::SendScanReport(){}
    void Board::SendData(){}
    void Board::ReceiveData(){}

    
    
    
    
    
    
    
    
    
    void Board::HandleRoutine()
    {
        uint32_t result = m_radar.Scan();
        Serial.print("Scan Result: ");
        
        if(result >= 1000){
            double res = static_cast<double>(result);
            Serial.print(res * 1e-3);
            Serial.println("m");
        }

        else if(result < 1000 && result >= 10){
            double res = static_cast<double>(result);
            Serial.print(res * 1e-1);
            Serial.println("cm");
        }


        else if(result == 0)
           Serial.print("soft object detected or scan out of bounds -- anomaly");
        
        
        else{
            Serial.print("Hardware Faulty");
            while(1);//Block the mf
        }

        Serial.println("\n");
        m_motor.Rotate();
    }

    
    
    
    
    
    
    
    
    
    void Board::Send(){}
    void Board::Receive(){}