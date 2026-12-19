    
    #include "board.h"
    #include"motor_steps.h"

    //Constructor
    Board::Board():
    m_esp(),
    m_radar(),
    m_motor()
    {
    }
    
    void Board::Init()
    {
        m_esp.Init();
        m_radar.Init(coverage);
        m_motor.Init(ScanMode::fast);
    }


    void Board::SendScanReport(){}
    void Board::SendData(){}
    void Board::ReceiveData(){}

    void Board::HandleRoutine()
    {
        uint32_t result = m_radar.Scan();
        Serial.println("Scan Result(in mm): ");
        Serial.println(result);
        m_motor.Rotate();
    }

    void Board::Send(){

    }

    void Board::Receive(){
        
    }