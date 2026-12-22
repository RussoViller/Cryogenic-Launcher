// Fontes dos materiais da poltrona e da neve (assets/companion/snow/*.filamat), para o Filament 1.82.0.
// Compilar este arquivo com clang++/libc++ e as bibliotecas estáticas do pacote "filament-v1.82.0-linux"; rodar gera mobile/*.filamat.
// snow_bake.py gera snow.bin (partículas) e sofa.glb a partir do modelo da poltrona.
#include <filamat/MaterialBuilder.h>
#include <filamat/Package.h>
// o pacote do Filament não traz este cabeçalho: só o que é usado aqui, com espaço de sobra para o objeto
namespace utils { class JobSystem { public: explicit JobSystem(unsigned threads=0,unsigned adoptable=1) noexcept; void adopt(); private: alignas(64) char room[1<<18]; }; }
#include <fstream>
#include <sstream>
#include <cstdio>
#include <unistd.h>
using namespace filamat; using MB=MaterialBuilder;
static std::string rd(const char*p){ std::ifstream f(p); std::stringstream s; s<<f.rdbuf(); return s.str(); }
int main(int c,char**v){ bool desk=c>1; MB::init(); static utils::JobSystem js; js.adopt();
  auto base=[&](MB&b,const char*n){ b.name(n).shading(filament::Shading::UNLIT).platform(desk?MB::Platform::DESKTOP:MB::Platform::MOBILE).targetApi(desk?MB::TargetApi::OPENGL:MB::TargetApi::OPENGL|MB::TargetApi::VULKAN).flipUV(false).optimization(MB::Optimization::PERFORMANCE)
     .variantFilter(uint32_t(filament::UserVariantFilterBit::DIRECTIONAL_LIGHTING)|uint32_t(filament::UserVariantFilterBit::DYNAMIC_LIGHTING)|uint32_t(filament::UserVariantFilterBit::SHADOW_RECEIVER)|uint32_t(filament::UserVariantFilterBit::SKINNING)|uint32_t(filament::UserVariantFilterBit::VSM)|uint32_t(filament::UserVariantFilterBit::FOG)|uint32_t(filament::UserVariantFilterBit::SSR)|uint32_t(filament::UserVariantFilterBit::STE)); };
  std::string d=desk?"desk/":"mobile/";
  auto out=[&](MB&b,std::string n){ Package p=b.build(js); if(!p.isValid()){ printf("ERRO %s\n",n.c_str()); _exit(1);} std::ofstream(d+n,std::ios::binary).write((const char*)p.getData(),p.getSize()); printf("%s %zu\n",(d+n).c_str(),p.getSize()); };
  std::string a=rd("sofa.vs"),b=rd("sofa.fs"),e=rd("snow.vs"),f=rd("snow.fs");
  { MB m; base(m,"cryo_sofa"); m.require(filament::VertexAttribute::UV0).parameter("baseColorMap",MB::SamplerType::SAMPLER_2D).parameter("front",MB::UniformType::FLOAT,MB::ParameterPrecision::HIGH)
      .variable(MB::Variable::CUSTOM0,"obj",MB::ParameterPrecision::HIGH).blending(filament::BlendingMode::MASKED).maskThreshold(0.5f).alphaToCoverage(true).doubleSided(true).culling(MB::CullingMode::NONE).materialVertex(a.c_str()).material(b.c_str()); out(m,"sofa.filamat"); }
  { MB m; base(m,"cryo_snow"); m.require(filament::VertexAttribute::UV0).require(filament::VertexAttribute::CUSTOM0).require(filament::VertexAttribute::CUSTOM1).parameter("time",MB::UniformType::FLOAT,MB::ParameterPrecision::HIGH)
      .variable(MB::Variable::CUSTOM0,"look").variable(MB::Variable::CUSTOM1,"tint").blending(filament::BlendingMode::TRANSPARENT).depthWrite(false).culling(MB::CullingMode::NONE).materialVertex(e.c_str()).material(f.c_str()); out(m,"snow.filamat"); }
  fflush(stdout); _exit(0); }
