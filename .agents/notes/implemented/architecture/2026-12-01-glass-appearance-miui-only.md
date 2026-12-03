# Agent Note: 玻璃外观档位复用 miuix 材质而不引入其他模糊引擎

Status: implemented

## Problem
玻璃外观需要提供多个可选档位，并为每档定义材质与光学样式。若每个档位各自引入一套模糊引擎，跨端渲染、开关回落与性能口径都要分别维护，档位之间也不再有共同的底层材质语义。外观配置需要一层稳定的模型，让档位、模糊半径、不透明度与渐进模糊开关都经同一条路径持久化并驱动重组。

## Decision
档位以液态玻璃为首选，另有超薄透亮、超薄、常规与自定义档，对应 legado-with-MD3 的 `HazeLegado` 档位模型；液态玻璃以 `GlassStyles.BionicMediumDemiboldMotion` 为基底并强化折射率、反射强度与边缘厚度，其余档位沿用 `GlassDefaults.style(isDark)`。档位与样式模型参考 legado-with-MD3，底层材质与光学样式仍只用 miuix-material 预设，不引入其他模糊引擎。`GlassAppearance` 持有档位、模糊半径、表面不透明度与渐进模糊开关，经 `LocalPreferencePort` 持久化；`AppGlassHost` 每次组合读取配置并写入 `AppGlass.LocalAppearance`，缺失时回落 `GlassAppearance.DEFAULT`。当前档位与渲染约束见[玻璃分流层](../../../../Docs/模块/shared/玻璃分流层.md)。

## Alternatives considered
**为每个档位引入独立模糊引擎。** 可以让单档效果更自由，但每多一种引擎就多一套跨端渲染与性能口径，开关回落与采样层约束也要按引擎分别验证；本应用已有的玻璃分流层以 miuix 为唯一底座，多引擎会破坏这一既有归属。

**只保留单一液态玻璃档位。** 减少配置面，但失去超薄透亮、超薄、常规与自定义的视觉区分，无法满足外观档位的可见需求。

**由各页面自行保存样式参数并直接传给玻璃组件。** 会让档位、半径、透明度与渐进模糊分散到多个调用点，与 `LocalPreferencePort` 的单一持久化入口冲突，漏读配置的页面会与其余页视觉不一致。

## Consequences
档位与样式模型有单一持有者，所有玻璃组件从同一份 `AppGlass.LocalAppearance` 取样式；配置缺失时统一回落到默认档。代价是效果边界限定在 miuix-material 预设内，不能通过换模糊引擎获得额外视觉能力；档位扩展必须落在这套模型与预设之内。