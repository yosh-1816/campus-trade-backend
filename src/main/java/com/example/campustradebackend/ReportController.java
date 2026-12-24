package com.example.campustradebackend;

import com.example.campustradebackend.entity.Goods;
import com.example.campustradebackend.entity.Report;
import com.example.campustradebackend.repository.GoodsRepository;
import com.example.campustradebackend.repository.ReportRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/report")
public class ReportController {

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private GoodsRepository goodsRepository;

    @Autowired
    private FrozenUserGuard frozenGuard;

    // 提交举报：举报人身份以会话为准
    @PostMapping
    public Map<String, Object> submit(@RequestBody Report report, HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        report.setReporterId(user.getId());
        report.setReporterName(user.getUsername());

        Map<String, Object> res = new HashMap<>();
        String blocked = frozenGuard.check(report.getReporterId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        Optional<Goods> g = goodsRepository.findById(report.getGoodsId());
        if (g.isPresent()) report.setGoodsTitle(g.get().getTitle());
        report.setId(null);
        report.setStatus("待处理");
        reportRepository.save(report);
        res.put("code", 200);
        res.put("message", "举报已提交，我们会尽快处理");
        return res;
    }

    // 全部举报（仅管理员）
    @GetMapping
    public Map<String, Object> listAll(HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        res.put("code", 200);
        res.put("data", reportRepository.findAll());
        return res;
    }

    // 按状态查（仅管理员）
    @GetMapping("/status/{status}")
    public Map<String, Object> byStatus(@PathVariable String status, HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        res.put("code", 200);
        res.put("data", reportRepository.findByStatus(status));
        return res;
    }

    // 处理举报（仅管理员）
    @PatchMapping("/{id}/handle")
    public Map<String, Object> handle(@PathVariable Long id, @RequestParam String result,
                                      HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        Optional<Report> old = reportRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "举报记录不存在");
            return res;
        }
        Report r = old.get();
        r.setStatus("已处理");
        r.setHandleResult(result);
        reportRepository.save(r);
        res.put("code", 200);
        res.put("message", "处理成功");
        return res;
    }

    // 处理举报并下架商品（仅管理员）：一步完成「下架商品 + 标记举报已处理」
    @PatchMapping("/{id}/offline")
    public Map<String, Object> offline(@PathVariable Long id, HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        Optional<Report> old = reportRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "举报记录不存在");
            return res;
        }
        Report r = old.get();
        if (r.getGoodsId() == null) {
            res.put("code", 400);
            res.put("message", "该举报未关联商品");
            return res;
        }
        Optional<Goods> goodsOpt = goodsRepository.findById(r.getGoodsId());
        if (goodsOpt.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在或已被删除");
            return res;
        }
        Goods g = goodsOpt.get();
        if ("已下架".equals(g.getStatus())) {
            res.put("code", 400);
            res.put("message", "该商品已是下架状态");
            return res;
        }
        g.setStatus("已下架");
        goodsRepository.save(g);
        r.setStatus("已处理");
        String prev = r.getHandleResult();
        r.setHandleResult((prev == null || prev.isEmpty() ? "" : prev + "；") + "商品已下架");
        reportRepository.save(r);
        res.put("code", 200);
        res.put("message", "商品已下架，举报已处理");
        return res;
    }

    // 删除举报记录（仅管理员）
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        reportRepository.deleteById(id);
        res.put("code", 200);
        res.put("message", "删除成功");
        return res;
    }
}
