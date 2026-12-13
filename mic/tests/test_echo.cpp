#include "game_echo.h"
#include "real_instrument/session.h"
#include "test_support.h"
#include <iostream>
#include <random>
#include <vector>

int main() {
    constexpr double tau = 6.283185307179586;
    for (int rate : {44100,48000}) {
        for (int delay : {3127, 8279, 14721}) {
            ocarina::GameOutput game;
            ocarina::EchoFilter filter;
            real_instrument::RecognitionSession clean, raw;
            clean.Start();
            raw.Start();
            std::vector<int16_t> stereo;
            std::vector<float> reference;
            std::mt19937 rng(987);
            for (int i=0; i<44100*4; ++i) {
                double t=i/44100.;
                double v=.32*sin(tau*(330*t+12*t*t))+.20*sin(tau*523.25*t)
                        +.13*sin(tau*196*t)+.06*(int(rng()%2001)-1000)/1000.;
                stereo.push_back(int16_t(32767*v));
                stereo.push_back(int16_t(32000*v));
                reference.push_back((stereo[2*i]+stereo[2*i+1])/65536.f);
            }
            auto original = stereo;
            auto sample = [&](double i) {
                int a=int(i);
                return reference[a]+(reference[a+1]-reference[a])*(i-a);
            };
            int written=0, n=rate/100;
            double before=0, after=0, external=0, distortion=0;
            std::string recognized, unfiltered;
            double notes[]={987.77,1174.66,880,987.77,1174.66,880};
            for(int b=0;b<300;++b) {
                // Irregular playback bursts and a simulated speaker impulse response.
                int pos=delay+441*b;
                while (written<pos+441) {
                    game.write(stereo.data()+written*2, 720);
                    written+=720;
                }
                float audio[480], wanted[480];
                for(int i=0;i<n;++i) {
                    double index=441*b+i*44100./rate;
                    int songTime=b-50;
                    double hz=songTime>=0 && songTime<210 && songTime%35<25 ? notes[songTime/35] : 0;
                    wanted[i]=float(.078*sin(tau*hz*(b*.01+double(i)/rate)));
                    audio[i]=wanted[i]+.33*sample(index+3)+.12*sample(index);
                    if (b>=12 && b<50) before+=audio[i]*audio[i];
                }
                auto r=raw.Process(audio,n,1,rate,b*.01);
                if (r.song) unfiltered=r.song->id;
                filter.process(game,audio,n,rate);
                for (int i=0;i<n;++i) {
                    if (b>=12 && b<50) after+=audio[i]*audio[i];
                    if (b>=50) {
                        external+=wanted[i]*wanted[i];
                        distortion+=std::pow(audio[i]-wanted[i],2);
                    }
                }
                auto f=clean.Process(audio,n,1,rate,b*.01);
                if (f.song) recognized=f.song->id;
            }
            std::cout<<rate<<" delay "<<delay<<" echo ratio "<<after/before<<" error "<<distortion/external
                     <<" raw ["<<unfiltered<<"] filtered ["<<recognized<<"]"<<std::endl;
            CHECK(stereo==original);
            CHECK(unfiltered.empty());
            CHECK(after < .1*before);
            CHECK(distortion < .35*external);
            CHECK(recognized=="Zelda's Lullaby");
        }
    }
}
