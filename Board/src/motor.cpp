   #include "motor.h"

    //Constructor;
    Motor::Motor():
    m_mode(ScanMode::fast),
    m_index{1, false},
    m_no_of_scans(no_of_fast_mode_scans),
    m_sweep_angle(static_cast<int16_t>((steps_per_rev*fast_mode_sweep_angle)/360)),
    motor(steps_per_rev, m_in1, m_in3, m_in2, m_in4)
    {
    }

    void Motor::Init(ScanMode mode)
    {
        pinMode(m_in1, OUTPUT);
        pinMode(m_in2, OUTPUT);
        pinMode(m_in3, OUTPUT);
        pinMode(m_in4, OUTPUT);

        motor.setSpeed(rpm);
        SetScanMode(mode);
        ReleaseMotor();
        //Serial.println("--Init Seq complete--");
        SetNextIndex();
    }

    void Motor::ResetPosition()
    {
        while(m_index.step_index != 1) Rotate();
    }

    void Motor::ReleaseMotor(){
      digitalWrite(m_in1, LOW);
      digitalWrite(m_in2, LOW);
      digitalWrite(m_in3, LOW);
      digitalWrite(m_in4, LOW);
    }

    void Motor::SetNextIndex()
    {
        if(m_index.step_index == m_no_of_scans || m_index.step_index == 1)
        {
          //Serial.print("Limit Reached : ");
          //Serial.print(m_index.isAscending);
            m_index.isAscending = !m_index.isAscending;
          //Serial.print(" ,New Sign : ");
          //Serial.println(m_index.isAscending);
        }


        if(m_index.isAscending){
            m_index.step_index++;
            return;
        }

        m_index.step_index--;
        return;
    }

    int16_t Motor::GetNoOfSteps(){

        int16_t scalar = 1;
        if(!m_index.isAscending) {scalar = -1;}
        int16_t steps = (m_sweep_angle) * (scalar);

        /*Serial.print("Steps : ");
        Serial.print(steps);
        Serial.print("  ,Index : ");
        Serial.println(m_index.step_index);
*/
        SetNextIndex();

        return steps;
    }

    void Motor::Rotate()
    {

        motor.step(GetNoOfSteps());

        //give the motor some time to get to its position before releasing it
        delay(100);

        ReleaseMotor();
    }

        void Motor::SetScanMode(ScanMode mode)
    {
        //Avoid Unnecessary Operations
        if(m_mode == mode)
            return;

        ResetPosition();
        
        //Set new Scan Mode
        m_mode = mode;

        
        //Lightning Fast Switch Case
        switch (m_mode)
        {
        case (ScanMode::accurate):
            m_no_of_scans = no_of_accurate_mode_scans;
            m_sweep_angle = static_cast<int16_t>((steps_per_rev*accurate_mode_sweep_angle)/360);
            return;
        
        default:
            m_no_of_scans = no_of_fast_mode_scans;
            m_sweep_angle = static_cast<int16_t>((steps_per_rev*fast_mode_sweep_angle)/360);
        }        
    }