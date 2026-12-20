   #include "motor.h"












   //Constructor;
    Motor::Motor():
    m_scan_rate(4),
    m_index(m_scan_rate),
    m_sweep_angle(static_cast<int16_t>(m_steps_per_rev/m_scan_rate)),
    motor(m_steps_per_rev, m_in1, m_in3, m_in2, m_in4)
    {
    }

    
    
    
    
    
    
    
    
    
    
    
    void Motor::Init(uint16_t scan_rate)
    {
        pinMode(m_in1, OUTPUT);
        pinMode(m_in2, OUTPUT);
        pinMode(m_in3, OUTPUT);
        pinMode(m_in4, OUTPUT);

        motor.setSpeed(m_rpm);
        SetScanRate(scan_rate);
        ReleaseMotor();
    }

    
    
    
    
    
    
    
    
    
    
    
    void Motor::ResetPosition()
    {
        while(m_index.GetIndex() != 1) Rotate();
    }

    
    
    
    
    
    
    
    
    
    
    
    void Motor::ReleaseMotor(){
      digitalWrite(m_in1, LOW);
      digitalWrite(m_in2, LOW);
      digitalWrite(m_in3, LOW);
      digitalWrite(m_in4, LOW);
    }

    
    
    
    
    
    
    
    
    
    void Motor::Rotate()
    {
        int16_t steps = (m_sweep_angle) * (m_index.HandleIndex());
        motor.step(steps);
        //give the motor some time to get to its position before releasing it
        delay(100);
        ReleaseMotor();
    }

    
    
    
    
    
    
    
    
    
    void Motor::SetScanRate(uint16_t scan_rate) 
    {
        ResetPosition();

        m_scan_rate = BinarySearch(scan_rate, SIZE, &PERMITTED_NO_OF_SCANS[0]);


        switch (m_scan_rate)
        {
        case 0://bleeding behavior intended
        case 1:
            m_sweep_angle = 0;
            break;
        
        default:
            m_sweep_angle = m_steps_per_rev/m_scan_rate;
            break;
        }

        m_index.UpdateLimit(m_scan_rate);
    }

    
    
    
    
    
    
    
    
    
    uint16_t Motor::BinarySearch(uint16_t requested_scan_rate, size_t size, const uint16_t* arr)
    {
    
        if(arr == nullptr)
            return 0;//No rotations then

        if(size <= 1)
            return *arr;

        size_t mid = static_cast<size_t>(size/2);

        if(*(arr+mid) == requested_scan_rate)
            return requested_scan_rate;

        if(*(arr+mid) > requested_scan_rate)
            return BinarySearch(requested_scan_rate, mid, arr);

        else
            return BinarySearch(requested_scan_rate, size - mid - 1, arr + mid + 1);
    }