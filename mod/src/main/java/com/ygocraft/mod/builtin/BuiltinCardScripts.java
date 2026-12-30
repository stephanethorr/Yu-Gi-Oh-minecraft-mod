package com.ygocraft.mod.builtin;

import com.ygocraft.cards.lob.LobScripts;
import com.ygocraft.engine.effect.CardScriptRegistry;
import com.ygocraft.mod.api.CardScriptProvider;

/** Scripts fournis par YGOCraft lui-même (une ligne par extension). */
public final class BuiltinCardScripts implements CardScriptProvider {
    @Override
    public void registerScripts(CardScriptRegistry registry) {
        LobScripts.registerAll(registry);
        com.ygocraft.cards.mrd.MrdScripts.registerAll(registry);
        com.ygocraft.cards.mrl.MrlScripts.registerAll(registry);
        com.ygocraft.cards.psv.PsvScripts.registerAll(registry);
        com.ygocraft.cards.lon.LonScripts.registerAll(registry);
        com.ygocraft.cards.lod.LodScripts.registerAll(registry);
        com.ygocraft.cards.pgd.PgdScripts.registerAll(registry);
        com.ygocraft.cards.mfc.MfcScripts.registerAll(registry);
        com.ygocraft.cards.dcr.DcrScripts.registerAll(registry);
        com.ygocraft.cards.ioc.IocScripts.registerAll(registry);
        com.ygocraft.cards.ast.AstScripts.registerAll(registry);
        com.ygocraft.cards.sod.SodScripts.registerAll(registry);
        com.ygocraft.cards.rds.RdsScripts.registerAll(registry);
        com.ygocraft.cards.fet.FetScripts.registerAll(registry);
        com.ygocraft.cards.tlm.TlmScripts.registerAll(registry);
        com.ygocraft.cards.crv.CrvScripts.registerAll(registry);
        com.ygocraft.cards.een.EenScripts.registerAll(registry);
        com.ygocraft.cards.soi.SoiScripts.registerAll(registry);
        com.ygocraft.cards.eoj.EojScripts.registerAll(registry);
        com.ygocraft.cards.potd.PotdScripts.registerAll(registry);
        com.ygocraft.cards.cdip.CdipScripts.registerAll(registry);
        com.ygocraft.cards.ston.StonScripts.registerAll(registry);
        com.ygocraft.cards.fotb.FotbScripts.registerAll(registry);
        com.ygocraft.cards.taev.TaevScripts.registerAll(registry);
        com.ygocraft.cards.glas.GlasScripts.registerAll(registry);
        com.ygocraft.cards.ptdn.PtdnScripts.registerAll(registry);
        com.ygocraft.cards.lodt.LodtScripts.registerAll(registry);
        com.ygocraft.cards.tdgs.TdgsScripts.registerAll(registry);
        com.ygocraft.cards.csoc.CsocScripts.registerAll(registry);
        com.ygocraft.cards.fusion.FusionScripts.register(registry);
        com.ygocraft.cards.special.SpecialScripts.registerAll(registry);
        com.ygocraft.cards.crms.CrmsScripts.registerAll(registry);
        com.ygocraft.cards.rgbt.RgbtScripts.registerAll(registry);
        com.ygocraft.cards.anpr.AnprScripts.registerAll(registry);
        com.ygocraft.cards.sovr.SovrScripts.registerAll(registry);
        com.ygocraft.cards.abpf.AbpfScripts.registerAll(registry);
        com.ygocraft.cards.tshd.TshdScripts.registerAll(registry);
        com.ygocraft.cards.drev.DrevScripts.registerAll(registry);
        com.ygocraft.cards.stbl.StblScripts.registerAll(registry);
        com.ygocraft.cards.dp10.Dp10Scripts.registerAll(registry);
        com.ygocraft.cards.stor.StorScripts.registerAll(registry);
        com.ygocraft.cards.ha04.Ha04Scripts.registerAll(registry);
        com.ygocraft.cards.exvc.ExvcScripts.registerAll(registry);
        com.ygocraft.cards.dp11.Dp11Scripts.registerAll(registry);
        com.ygocraft.cards.dt05.Dt05Scripts.registerAll(registry);
        com.ygocraft.cards.genf.GenfScripts.registerAll(registry);
        com.ygocraft.cards.dt05b.Dt05bScripts.registerAll(registry);
        com.ygocraft.cards.phsw.PhswScripts.registerAll(registry);
        com.ygocraft.cards.ha05.Ha05Scripts.registerAll(registry);
        com.ygocraft.cards.orcs.OrcsScripts.registerAll(registry);
        com.ygocraft.cards.dt06.Dt06Scripts.registerAll(registry);
        com.ygocraft.cards.gaov.GaovScripts.registerAll(registry);
        com.ygocraft.cards.dt06c.Dt06cScripts.registerAll(registry);
        com.ygocraft.cards.ha06.Ha06Scripts.registerAll(registry);
        com.ygocraft.cards.redu.ReduScripts.registerAll(registry);
        com.ygocraft.cards.dt07.Dt07Scripts.registerAll(registry);
        com.ygocraft.cards.abyr.AbyrScripts.registerAll(registry);
        com.ygocraft.cards.cblz.CblzScripts.registerAll(registry);
        com.ygocraft.cards.dt07b.Dt07bScripts.registerAll(registry);
        com.ygocraft.cards.ha07.Ha07Scripts.registerAll(registry);
        com.ygocraft.cards.ltgy.LtgyScripts.registerAll(registry);
        com.ygocraft.cards.numh.NumhScripts.registerAll(registry);
        com.ygocraft.cards.jotl.JotlScripts.registerAll(registry);
        com.ygocraft.cards.shsp.ShspScripts.registerAll(registry);
        com.ygocraft.cards.lval.LvalScripts.registerAll(registry);
        com.ygocraft.cards.drlg.DrlgScripts.registerAll(registry);
        com.ygocraft.cards.prio.PrioScripts.registerAll(registry);
        com.ygocraft.cards.duea.DueaScripts.registerAll(registry);
        com.ygocraft.cards.nech.NechScripts.registerAll(registry);
        com.ygocraft.cards.sece.SeceScripts.registerAll(registry);
        com.ygocraft.cards.thsf.ThsfScripts.registerAll(registry);
        com.ygocraft.cards.wsup.WsupScripts.registerAll(registry);
        com.ygocraft.cards.cros.CrosScripts.registerAll(registry);
        com.ygocraft.cards.dpbc.DpbcScripts.registerAll(registry);
        com.ygocraft.cards.drl2.Drl2Scripts.registerAll(registry);
        com.ygocraft.cards.core.CoreScripts.registerAll(registry);
    }
}
