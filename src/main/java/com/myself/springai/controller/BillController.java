package com.myself.springai.controller;

import com.alibaba.excel.EasyExcel;
import com.myself.springai.bean.entity.Bill;
import com.myself.springai.mapper.BillMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/bill")
public class BillController {

    @Autowired
    private BillMapper billMapper;

    @PostMapping("/importBill")
    public ResponseEntity<String> importBill(@RequestParam("file") MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body("请上传要导入的 xlsx 文件");
        }

        List<Bill> bills = EasyExcel.read(file.getInputStream())
                .head(Bill.class)
                .sheet()
                .doReadSync();

        for (Bill bill : bills) {
            billMapper.insertBill(bill);
        }

        return ResponseEntity.ok("导入成功，共 " + bills.size() + " 条");
    }
}
