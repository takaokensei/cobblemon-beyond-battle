
    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void steelRepairsConnectedAnvils(class_4516 h) {
        var s = new Scene(h, "scizor level=90", "setblock {0 0 5} damaged_anvil[facing=east]",
            "setblock {1 0 5} chipped_anvil[facing=west]", "setblock {-2 0 5} damaged_anvil");
        s.aim(0.5, 0.65, 5.5);
        s.expect(() -> s.is("block {0 0 5} anvil[facing=east]") && s.is("block {1 0 5} anvil[facing=west]"),
            () -> h.method_46226(s.is("block {-2 0 5} damaged_anvil"), "jumped a gap"));
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE)
    public void steelHonorsClaimAtContact(class_4516 h) {
        var s = new Scene(h, "aron level=60", "setblock {0 0 5} chipped_anvil");
        s.aim(0.5, 0.65, 5.5);
        var plan = dev.companions.work.FieldPlan.Companion.make(s.trainer, List.of(s.partner), false);
        var at = s.at.method_10069(0, 0, 5);
        CLAIMED.add(at);
        try {
            h.method_46226(plan instanceof dev.companions.work.FieldPlan.Ready ready && ready.getWork().apply() == 0
                && ready.getWork().getDenied() && s.is("block {0 0 5} chipped_anvil"), "ignored claim");
            h.method_36036();
        } finally {
            CLAIMED.remove(at);
        }
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = 140)
    public void steelCancelBeforeImpact(class_4516 h) {
        var s = new Scene(h, "aron level=60", "setblock {0 0 5} damaged_anvil");
        s.aim(0.5, 0.65, 5.5);
        h.method_35951(25, () -> h.method_46226(s.order("trabalha") == 1, "order refused"));
        h.method_35951(30, () -> FieldChecks.order(s.trainer, "parar"));
        h.method_35951(125, () -> {
            h.method_46226(s.is("block {0 0 5} damaged_anvil"), "repaired after cancel");
            h.method_36036();
        });
    }

    @class_6302(method_35936 = FabricGameTest.EMPTY_STRUCTURE, method_35932 = LIMIT + 5)
    public void steelRepairsFourOfSixWithoutLoss(class_4516 h) {
        var s = new Scene(h, "aron level=60");
        h.method_35951(20, () -> s.run("summon item {0.5 0.1 5.5} {Item:{id:\"minecraft:damaged_anvil\",count:6}}"));
        s.aim(0.5, 0, 5.5);
        s.expect(() -> s.has("minecraft:anvil") == 4, () -> {
            var drops = h.method_35943().method_8390(class_1542.class, new class_238(s.at).method_1014(7),
                item -> !item.method_31481() && (item.method_6983().method_31574(class_1802.field_8427)
                    || item.method_6983().method_31574(class_1802.field_8782))); // damaged or repaired
            int loose = drops.stream().mapToInt(item -> item.method_6983().method_7947()).sum();
            h.method_46226(loose + s.has("minecraft:anvil") + s.has("minecraft:damaged_anvil") == 6,
                "anvil lost or duplicated");
        });
    }
